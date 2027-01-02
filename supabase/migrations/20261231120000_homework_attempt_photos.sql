begin;

alter table public.homework_attempts
    add column photo_ids uuid[] not null default '{}',
    drop constraint homework_attempts_check,
    add constraint homework_attempts_has_answer
        check (answer_text ~ '[^[:space:]]' or answer_url <> '' or cardinality(photo_ids) > 0),
    add constraint homework_attempts_photo_limit check (cardinality(photo_ids) <= 4);

-- Photos share the attempt's transaction and retention. Feeds return only IDs.
create table public.homework_attempt_photos (
    attempt_id uuid not null references public.homework_attempts(id) on delete cascade,
    photo_id uuid not null,
    jpeg bytea not null check (
        octet_length(jpeg) between 5 and 1048576
        and substring(jpeg from 1 for 3) = decode('ffd8ff', 'hex')
        and substring(jpeg from octet_length(jpeg) - 1 for 2) = decode('ffd9', 'hex')
    ),
    primary key (attempt_id, photo_id)
);
alter table public.homework_attempt_photos enable row level security;
revoke all on public.homework_attempt_photos from public, anon, authenticated, service_role;
grant select on public.homework_attempt_photos to authenticated;
create policy "Read photos of visible homework attempts" on public.homework_attempt_photos
    for select to authenticated using (
        exists (select 1 from public.homework_attempts a where a.id = homework_attempt_photos.attempt_id)
    );

create function public.get_homework_attempt_photo(p_attempt_id uuid, p_photo_id uuid)
returns text
language sql stable security invoker set search_path = '' as $$
    select encode(p.jpeg, 'base64') from public.homework_attempt_photos p
    where (p.attempt_id, p.photo_id) = (p_attempt_id, p_photo_id);
$$;
revoke all on function public.get_homework_attempt_photo(uuid, uuid) from public, anon, authenticated, service_role;
grant execute on function public.get_homework_attempt_photo(uuid, uuid) to authenticated;

create function private.homework_photo_ids(photos jsonb) returns uuid[]
language plpgsql immutable set search_path = '' as $$
declare
    ids uuid[] := '{}';
    item jsonb;
    id uuid;
begin
    if jsonb_typeof(photos) is distinct from 'array' then
        raise exception 'homework_invalid_photos' using errcode = '22023';
    end if;
    if jsonb_array_length(photos) > 4 then
        raise exception 'homework_invalid_photos' using errcode = '22023';
    end if;
    for item in select value from jsonb_array_elements(photos) loop
        if jsonb_typeof(item->'id') is distinct from 'string'
            or (item ? 'jpeg' and (jsonb_typeof(item->'jpeg') <> 'string'
                or length(item->>'jpeg') > 1398104)) then
            raise exception 'homework_invalid_photos' using errcode = '22023';
        end if;
        id := (item->>'id')::uuid;
        if id = any(ids) then raise exception 'homework_invalid_photos' using errcode = '22023'; end if;
        ids := array_append(ids, id);
    end loop;
    return ids;
end;
$$;

-- A retained photo can come only from this attempt or the author's preceding attempt.
-- The caller locks the attempt or membership before resolving and writing any bytes.
create function private.replace_homework_photos(
    target uuid, source uuid, photos jsonb, ids uuid[]
) returns void
language plpgsql set search_path = '' as $$
declare
    item jsonb;
    id uuid;
    retained bytea;
    jpeg_bytes bytea;
begin
    for item in select value from jsonb_array_elements(photos) loop
        id := (item->>'id')::uuid;
        select p.jpeg into retained from public.homework_attempt_photos p
        where (p.attempt_id, p.photo_id) = (source, id);
        if item ? 'jpeg' then
            jpeg_bytes := decode(item->>'jpeg', 'base64');
            if target = source and retained is not null and retained <> jpeg_bytes then
                raise exception 'homework_attempt_changed' using errcode = 'PT409';
            end if;
        else
            jpeg_bytes := retained;
        end if;
        if jpeg_bytes is null then raise exception 'homework_invalid_photos' using errcode = '22023'; end if;
        insert into public.homework_attempt_photos (attempt_id, photo_id, jpeg)
        values (target, id, jpeg_bytes) on conflict (attempt_id, photo_id) do nothing;
    end loop;
    delete from public.homework_attempt_photos p where p.attempt_id = target and p.photo_id <> all(ids);
end;
$$;
revoke all on function private.homework_photo_ids(jsonb), private.replace_homework_photos(uuid, uuid, jsonb, uuid[])
    from public, anon, authenticated, service_role;

create function public.submit_homework_answer(
    p_group_id uuid, p_message_id text, p_attempt_id uuid, p_previous_attempt_id uuid,
    p_answer_text text, p_answer_url text, p_photos jsonb
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
    student uuid := auth.uid();
    assignment public.discord_homework%rowtype;
    attempt public.homework_attempts%rowtype;
    answer text := btrim(coalesce(p_answer_text, ''));
    url text := btrim(coalesce(p_answer_url, ''));
    ids uuid[];
    submitted timestamptz;
begin
    select * into assignment from public.discord_homework h
    where h.group_id = p_group_id and h.message_id = p_message_id and h.accepts_submissions
    for share;
    if not found then raise exception 'homework_access_denied' using errcode = '42501'; end if;

    perform 1 from public.group_memberships m
    where m.group_id = p_group_id and m.student_id = student for update;
    if not found then raise exception 'homework_access_denied' using errcode = '42501'; end if;

    ids := private.homework_photo_ids(p_photos);
    select * into attempt from public.homework_attempts a where a.id = p_attempt_id
        and (a.group_id, a.message_id, a.student_id) = (p_group_id, p_message_id, student);
    if found then
        if attempt.revision = 1 and (attempt.answer_text, attempt.answer_url, attempt.photo_ids) = (answer, url, ids) then
            perform private.replace_homework_photos(attempt.id, attempt.id, p_photos, ids);
            return to_jsonb(attempt);
        end if;
        raise exception 'homework_attempt_changed' using errcode = 'PT409';
    end if;

    select * into attempt from public.homework_attempts a
    where (a.group_id, a.message_id, a.student_id) = (p_group_id, p_message_id, student)
    order by a.attempt_number desc limit 1;
    if attempt.id is distinct from p_previous_attempt_id
        or (attempt.id is not null and attempt.status <> 'returned') then
        raise exception 'homework_attempt_changed' using errcode = 'PT409';
    end if;

    submitted := clock_timestamp();
    insert into public.homework_attempts (
        id, group_id, message_id, student_id, attempt_number, answer_text, answer_url, photo_ids, submitted_at, late
    ) values (
        p_attempt_id, p_group_id, p_message_id, student, coalesce(attempt.attempt_number, 0) + 1,
        answer, url, ids, submitted, coalesce(attempt.late, submitted > assignment.due_at, false)
    ) returning * into attempt;
    perform private.replace_homework_photos(attempt.id, p_previous_attempt_id, p_photos, ids);
    return to_jsonb(attempt);
end;
$$;

create function public.edit_homework_answer(
    p_attempt_id uuid, p_revision integer, p_answer_text text, p_answer_url text, p_photos jsonb
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
    attempt public.homework_attempts%rowtype;
    answer text := btrim(coalesce(p_answer_text, ''));
    url text := btrim(coalesce(p_answer_url, ''));
    ids uuid[];
begin
    select a.* into attempt from public.homework_attempts a
    join public.group_memberships m on m.group_id = a.group_id and m.student_id = a.student_id
    where a.id = p_attempt_id and a.student_id = auth.uid() for update of a for key share of m;
    if not found then raise exception 'homework_access_denied' using errcode = '42501'; end if;
    if attempt.status <> 'pending' then raise exception 'homework_attempt_changed' using errcode = 'PT409'; end if;

    ids := case when p_photos is null then attempt.photo_ids else private.homework_photo_ids(p_photos) end;
    if (attempt.answer_text, attempt.answer_url, attempt.photo_ids) = (answer, url, ids) then
        if p_photos is not null then
            perform private.replace_homework_photos(attempt.id, attempt.id, p_photos, ids);
        end if;
        return to_jsonb(attempt);
    end if;
    if attempt.revision is distinct from p_revision then
        raise exception 'homework_attempt_changed' using errcode = 'PT409';
    end if;

    update public.homework_attempts
    set answer_text = answer, answer_url = url, photo_ids = ids, revision = revision + 1, edited_at = clock_timestamp()
    where id = p_attempt_id returning * into attempt;
    if p_photos is not null then
        perform private.replace_homework_photos(attempt.id, attempt.id, p_photos, ids);
    end if;
    return to_jsonb(attempt);
end;
$$;

-- Older clients can continue editing text and links while retaining attached photos.
create or replace function public.submit_homework_answer(
    p_group_id uuid, p_message_id text, p_attempt_id uuid, p_previous_attempt_id uuid,
    p_answer_text text, p_answer_url text
) returns jsonb
language sql security invoker set search_path = '' as $$
    select public.submit_homework_answer(
        p_group_id, p_message_id, p_attempt_id, p_previous_attempt_id, p_answer_text, p_answer_url, '[]'::jsonb
    );
$$;
create or replace function public.edit_homework_answer(
    p_attempt_id uuid, p_revision integer, p_answer_text text, p_answer_url text
) returns jsonb
language sql security invoker set search_path = '' as $$
    select public.edit_homework_answer(p_attempt_id, p_revision, p_answer_text, p_answer_url, null::jsonb);
$$;

revoke all on function public.submit_homework_answer(uuid, text, uuid, uuid, text, text, jsonb),
    public.edit_homework_answer(uuid, integer, text, text, jsonb) from public, anon, authenticated, service_role;
grant execute on function public.submit_homework_answer(uuid, text, uuid, uuid, text, text, jsonb),
    public.edit_homework_answer(uuid, integer, text, text, jsonb) to authenticated;
notify pgrst, 'reload schema';
commit;

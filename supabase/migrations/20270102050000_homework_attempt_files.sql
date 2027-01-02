begin;

alter table public.homework_attempts
    add column file_attachments jsonb not null default '[]',
    drop constraint homework_attempts_has_answer,
    add constraint homework_attempts_has_answer check (
        answer_text ~ '[^[:space:]]' or answer_url <> '' or cardinality(photo_ids) > 0
        or jsonb_array_length(file_attachments) > 0
    );

-- Metadata travels with an attempt. File bytes are read individually under RLS.
create table public.homework_attempt_files (
    attempt_id uuid not null references public.homework_attempts(id) on delete cascade,
    file_id uuid not null,
    content bytea not null check (octet_length(content) between 1 and 8388608),
    primary key (attempt_id, file_id)
);
alter table public.homework_attempt_files enable row level security;
revoke all on public.homework_attempt_files from public, anon, authenticated, service_role;
grant select on public.homework_attempt_files to authenticated;
create policy "Read files of visible homework attempts" on public.homework_attempt_files
    for select to authenticated using (
        exists (select from public.homework_attempts a where a.id = homework_attempt_files.attempt_id)
    );

create function public.get_homework_attempt_file(p_attempt_id uuid, p_file_id uuid)
returns text
language sql stable security invoker set search_path = '' as $$
    select encode(f.content, 'base64') from public.homework_attempt_files f
    where (f.attempt_id, f.file_id) = (p_attempt_id, p_file_id);
$$;
revoke all on function public.get_homework_attempt_file(uuid, uuid) from public, anon, authenticated, service_role;
grant execute on function public.get_homework_attempt_file(uuid, uuid) to authenticated;

create function private.homework_file_manifest(files jsonb, source jsonb) returns jsonb
language plpgsql immutable set search_path = '' as $$
declare
    manifest jsonb := '[]';
    item jsonb;
    entry jsonb;
    id uuid;
    ids uuid[] := '{}';
    file_size integer;
    total integer := 0;
begin
    if jsonb_typeof(files) is distinct from 'array' then
        raise exception 'homework_invalid_files' using errcode = '22023';
    end if;
    if jsonb_array_length(files) > 5 then
        raise exception 'homework_invalid_files' using errcode = '22023';
    end if;
    for item in select value from jsonb_array_elements(files) loop
        if jsonb_typeof(item->'id') is distinct from 'string' then
            raise exception 'homework_invalid_files' using errcode = '22023';
        end if;
        id := (item->>'id')::uuid;
        if id = any(ids) then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
        ids := array_append(ids, id);
        if item ? 'content' then
            if jsonb_typeof(item->'name') is distinct from 'string'
               or char_length(btrim(item->>'name')) not between 1 and 200
               or item->>'name' ~ '[[:cntrl:]/\\]'
               or jsonb_typeof(item->'size') is distinct from 'number'
               or jsonb_typeof(item->'content') is distinct from 'string'
               or length(item->>'content') > 11184812 then
                raise exception 'homework_invalid_files' using errcode = '22023';
            end if;
            file_size := (item->>'size')::integer;
            entry := jsonb_build_object('id', id, 'name', item->>'name', 'size', file_size);
        else
            select value into entry from jsonb_array_elements(source) where value->>'id' = id::text;
            if not found then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
            file_size := (entry->>'size')::integer;
        end if;
        if file_size not between 1 and 8388608 then
            raise exception 'homework_invalid_files' using errcode = '22023';
        end if;
        total := total + file_size;
        manifest := manifest || jsonb_build_array(entry);
    end loop;
    if total > 16777216 then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
    return manifest;
end;
$$;

create function private.replace_homework_files(target uuid, source uuid, files jsonb) returns void
language plpgsql set search_path = '' as $$
declare
    item jsonb;
    id uuid;
    ids uuid[] := '{}';
    bytes bytea;
    retained bytea;
begin
    for item in select value from jsonb_array_elements(files) loop
        id := (item->>'id')::uuid;
        ids := array_append(ids, id);
        select f.content into retained from public.homework_attempt_files f
        where (f.attempt_id, f.file_id) = (source, id);
        if item ? 'content' then
            bytes := decode(item->>'content', 'base64');
            if octet_length(bytes) <> (item->>'size')::integer then
                raise exception 'homework_invalid_files' using errcode = '22023';
            end if;
            if target = source and retained is not null and retained <> bytes then
                raise exception 'homework_attempt_changed' using errcode = 'PT409';
            end if;
        else
            bytes := retained;
        end if;
        if bytes is null then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
        insert into public.homework_attempt_files(attempt_id, file_id, content)
        values (target, id, bytes) on conflict (attempt_id, file_id) do nothing;
    end loop;
    delete from public.homework_attempt_files f where f.attempt_id = target and f.file_id <> all(ids);
end;
$$;
revoke all on function private.homework_file_manifest(jsonb, jsonb), private.replace_homework_files(uuid, uuid, jsonb)
    from public, anon, authenticated, service_role;

create function public.submit_homework_answer(
    p_group_id uuid, p_message_id text, p_attempt_id uuid, p_previous_attempt_id uuid,
    p_answer_text text, p_answer_url text, p_photos jsonb, p_files jsonb
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
    student uuid := auth.uid();
    assignment public.discord_homework%rowtype;
    attempt public.homework_attempts%rowtype;
    answer text := btrim(coalesce(p_answer_text, ''));
    url text := btrim(coalesce(p_answer_url, ''));
    ids uuid[];
    manifest jsonb;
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
        manifest := private.homework_file_manifest(p_files, attempt.file_attachments);
        if attempt.revision = 1 and (attempt.answer_text, attempt.answer_url, attempt.photo_ids, attempt.file_attachments) = (answer, url, ids, manifest) then
            perform private.replace_homework_photos(attempt.id, attempt.id, p_photos, ids);
            perform private.replace_homework_files(attempt.id, attempt.id, p_files);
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

    manifest := private.homework_file_manifest(p_files, coalesce(attempt.file_attachments, '[]'));
    submitted := clock_timestamp();
    insert into public.homework_attempts (
        id, group_id, message_id, student_id, attempt_number, answer_text, answer_url, photo_ids, file_attachments, submitted_at, late
    ) values (
        p_attempt_id, p_group_id, p_message_id, student, coalesce(attempt.attempt_number, 0) + 1,
        answer, url, ids, manifest, submitted, coalesce(attempt.late, submitted > assignment.due_at, false)
    ) returning * into attempt;
    perform private.replace_homework_photos(attempt.id, p_previous_attempt_id, p_photos, ids);
    perform private.replace_homework_files(attempt.id, p_previous_attempt_id, p_files);
    return to_jsonb(attempt);
end;
$$;

create function public.edit_homework_answer(
    p_attempt_id uuid, p_revision integer, p_answer_text text, p_answer_url text, p_photos jsonb, p_files jsonb
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
    attempt public.homework_attempts%rowtype;
    answer text := btrim(coalesce(p_answer_text, ''));
    url text := btrim(coalesce(p_answer_url, ''));
    ids uuid[];
    manifest jsonb;
begin
    select a.* into attempt from public.homework_attempts a
    join public.group_memberships m on m.group_id = a.group_id and m.student_id = a.student_id
    where a.id = p_attempt_id and a.student_id = auth.uid() for update of a for key share of m;
    if not found then raise exception 'homework_access_denied' using errcode = '42501'; end if;
    if attempt.status <> 'pending' then raise exception 'homework_attempt_changed' using errcode = 'PT409'; end if;

    ids := case when p_photos is null then attempt.photo_ids else private.homework_photo_ids(p_photos) end;
    manifest := case when p_files is null then attempt.file_attachments
        else private.homework_file_manifest(p_files, attempt.file_attachments) end;
    if (attempt.answer_text, attempt.answer_url, attempt.photo_ids, attempt.file_attachments) = (answer, url, ids, manifest) then
        if p_photos is not null then
            perform private.replace_homework_photos(attempt.id, attempt.id, p_photos, ids);
        end if;
        if p_files is not null then perform private.replace_homework_files(attempt.id, attempt.id, p_files); end if;
        return to_jsonb(attempt);
    end if;
    if attempt.revision is distinct from p_revision then
        raise exception 'homework_attempt_changed' using errcode = 'PT409';
    end if;

    update public.homework_attempts
    set answer_text = answer, answer_url = url, photo_ids = ids, file_attachments = manifest, revision = revision + 1, edited_at = clock_timestamp()
    where id = p_attempt_id returning * into attempt;
    if p_photos is not null then
        perform private.replace_homework_photos(attempt.id, attempt.id, p_photos, ids);
    end if;
    if p_files is not null then perform private.replace_homework_files(attempt.id, attempt.id, p_files); end if;
    return to_jsonb(attempt);
end;
$$;

-- Existing clients retain files when editing text, links or photos.
create or replace function public.submit_homework_answer(
    p_group_id uuid, p_message_id text, p_attempt_id uuid, p_previous_attempt_id uuid,
    p_answer_text text, p_answer_url text, p_photos jsonb
) returns jsonb
language sql security invoker set search_path = '' as $$
    select public.submit_homework_answer(
        p_group_id, p_message_id, p_attempt_id, p_previous_attempt_id, p_answer_text, p_answer_url, p_photos, '[]'::jsonb
    );
$$;

create or replace function public.edit_homework_answer(
    p_attempt_id uuid, p_revision integer, p_answer_text text, p_answer_url text, p_photos jsonb
) returns jsonb
language sql security invoker set search_path = '' as $$
    select public.edit_homework_answer(p_attempt_id, p_revision, p_answer_text, p_answer_url, p_photos, null::jsonb);
$$;

revoke all on function public.submit_homework_answer(uuid, text, uuid, uuid, text, text, jsonb, jsonb),
    public.edit_homework_answer(uuid, integer, text, text, jsonb, jsonb) from public, anon, authenticated, service_role;
grant execute on function public.submit_homework_answer(uuid, text, uuid, uuid, text, text, jsonb, jsonb),
    public.edit_homework_answer(uuid, integer, text, text, jsonb, jsonb) to authenticated;
notify pgrst, 'reload schema';
commit;

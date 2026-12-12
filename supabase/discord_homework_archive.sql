begin;

create table public.discord_homework_completions (
    group_id uuid not null,
    message_id text not null,
    student_id uuid not null references auth.users (id) on delete cascade,
    primary key (group_id, message_id, student_id),
    foreign key (group_id, message_id)
        references public.discord_homework (group_id, message_id) on delete cascade
);

create index discord_homework_completions_student_idx
    on public.discord_homework_completions (student_id);
create index discord_homework_group_recent_idx
    on public.discord_homework (group_id, posted_at desc, message_id desc);

alter table public.discord_homework_completions enable row level security;
revoke all on public.discord_homework_completions from public, anon, authenticated, service_role;
grant select, insert, delete on public.discord_homework_completions to authenticated;

create policy "Students manage their own homework completion"
    on public.discord_homework_completions for all to authenticated
    using (
        student_id = (select auth.uid())
        and exists (
            select 1 from public.group_memberships m
            where m.group_id = discord_homework_completions.group_id
                and m.student_id = (select auth.uid())
        )
    )
    with check (
        student_id = (select auth.uid())
        and exists (
            select 1 from public.group_memberships m
            where m.group_id = discord_homework_completions.group_id
                and m.student_id = (select auth.uid())
        )
    );

create function public.get_student_homework()
returns table (
    group_id uuid,
    group_name text,
    archive_count bigint,
    completed boolean,
    message_id text,
    guild_id text,
    channel_id text,
    content text,
    attachment_names text[]
)
language sql stable security invoker set search_path = ''
as $$
    select g.id, g.name, (
            select count(*) - 1 from public.discord_homework d where d.group_id = g.id
        ), c.message_id is not null,
        h.message_id, h.guild_id, h.channel_id, h.content, h.attachment_names
    from public.group_memberships m
    join public.groups g on g.id = m.group_id
    cross join lateral (
        select d.*
        from public.discord_homework d
        where d.group_id = g.id
        order by d.posted_at desc, d.message_id desc
        limit 1
    ) h
    left join public.discord_homework_completions c
        on c.group_id = g.id and c.message_id = h.message_id and c.student_id = m.student_id
    where m.student_id = (select auth.uid())
    order by h.posted_at desc, g.id;
$$;

create function public.get_student_homework_archive(p_group_id uuid, p_before_message_id text)
returns table (
    message_id text,
    guild_id text,
    channel_id text,
    content text,
    attachment_names text[]
)
language sql stable security invoker set search_path = ''
as $$
    select h.message_id, h.guild_id, h.channel_id, h.content, h.attachment_names
    from public.discord_homework boundary
    join public.discord_homework h on h.group_id = boundary.group_id
    where boundary.group_id = p_group_id and boundary.message_id = p_before_message_id
        and (h.posted_at, h.message_id) < (boundary.posted_at, boundary.message_id)
        and exists (
            select 1 from public.group_memberships m
            where m.group_id = p_group_id and m.student_id = (select auth.uid())
        )
    order by h.posted_at desc, h.message_id desc
    limit 31;
$$;

create function public.set_student_homework_done(p_group_id uuid, p_message_id text, p_done boolean)
returns void
language plpgsql security invoker set search_path = ''
as $$
begin
    if p_done then
        insert into public.discord_homework_completions (group_id, message_id, student_id)
        values (p_group_id, p_message_id, (select auth.uid()))
        on conflict do nothing;
    else
        delete from public.discord_homework_completions
        where group_id = p_group_id and message_id = p_message_id and student_id = (select auth.uid());
    end if;
end;
$$;

revoke execute on function public.get_student_homework(),
    public.get_student_homework_archive(uuid, text), public.set_student_homework_done(uuid, text, boolean)
    from public, anon, authenticated, service_role;
grant execute on function public.get_student_homework(),
    public.get_student_homework_archive(uuid, text), public.set_student_homework_done(uuid, text, boolean)
    to authenticated;

commit;

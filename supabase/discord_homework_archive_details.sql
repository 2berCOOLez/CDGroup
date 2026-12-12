begin;

drop function public.get_student_homework_archive(uuid, text);

create function public.get_student_homework_archive(p_group_id uuid, p_before_message_id text)
returns table (
    message_id text,
    guild_id text,
    channel_id text,
    content text,
    attachment_names text[],
    posted_at timestamptz,
    completed boolean
)
language sql stable security invoker set search_path = ''
as $$
    select h.message_id, h.guild_id, h.channel_id, h.content, h.attachment_names,
        h.posted_at, c.message_id is not null
    from public.discord_homework boundary
    join public.discord_homework h on h.group_id = boundary.group_id
    left join public.discord_homework_completions c
        on c.group_id = h.group_id and c.message_id = h.message_id and c.student_id = (select auth.uid())
    where boundary.group_id = p_group_id and boundary.message_id = p_before_message_id
        and (h.posted_at, h.message_id) < (boundary.posted_at, boundary.message_id)
        and exists (
            select 1 from public.group_memberships m
            where m.group_id = p_group_id and m.student_id = (select auth.uid())
        )
    order by h.posted_at desc, h.message_id desc
    limit 31;
$$;

revoke execute on function public.get_student_homework_archive(uuid, text)
    from public, anon, authenticated, service_role;
grant execute on function public.get_student_homework_archive(uuid, text) to authenticated;

drop function public.get_student_homework();
create function public.get_student_homework()
returns table (
    group_id uuid, group_name text, archive_count bigint, completed boolean,
    message_id text, guild_id text, channel_id text, content text,
    attachment_names text[], posted_at timestamptz
)
language sql stable security invoker set search_path = ''
as $$
    select g.id, g.name, (
            select count(*) - 1 from public.discord_homework d where d.group_id = g.id
        ), c.message_id is not null,
        h.message_id, h.guild_id, h.channel_id, h.content, h.attachment_names, h.posted_at
    from public.group_memberships m
    join public.groups g on g.id = m.group_id
    cross join lateral (
        select d.* from public.discord_homework d
        where d.group_id = g.id
        order by d.posted_at desc, d.message_id desc
        limit 1
    ) h
    left join public.discord_homework_completions c
        on c.group_id = g.id and c.message_id = h.message_id and c.student_id = m.student_id
    where m.student_id = (select auth.uid())
    order by h.posted_at desc, g.id;
$$;
revoke execute on function public.get_student_homework() from public, anon, authenticated, service_role;
grant execute on function public.get_student_homework() to authenticated;
notify pgrst, 'reload schema';

commit;

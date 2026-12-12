begin;

create table public.discord_homework_groups (
    group_id uuid primary key references public.groups (id) on delete cascade
);

insert into public.discord_homework_groups (group_id)
select distinct group_id from public.discord_homework_cursors;

alter table public.discord_homework_groups enable row level security;
revoke all on public.discord_homework_groups from public, anon, authenticated, service_role;
grant select on public.discord_homework_groups to authenticated;

create policy "Users read homework sources for visible groups"
    on public.discord_homework_groups for select to authenticated
    using (exists (
        select 1 from public.groups g where g.id = discord_homework_groups.group_id
    ));

alter table public.discord_homework
    alter column guild_id drop not null,
    alter column channel_id drop not null,
    alter column posted_at set default now(),
    drop constraint discord_homework_message_id_check,
    add constraint discord_homework_source_check check (
        (
            guild_id is not null and channel_id is not null
            and message_id ~ '^[0-9]{1,20}$'
        ) or (
            guild_id is null and channel_id is null
            and message_id ~ '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
            and char_length(content) between 1 and 4000
            and content ~ '[^[:space:]]'
        )
    );

grant insert (group_id, message_id, content) on public.discord_homework to authenticated;

create policy "Teachers publish homework in their manual groups"
    on public.discord_homework for insert to authenticated
    with check (
        guild_id is null and channel_id is null
        and exists (
            select 1 from public.groups g
            where g.id = discord_homework.group_id and g.teacher_id = (select auth.uid())
        )
        and not exists (
            select 1 from public.discord_homework_groups d where d.group_id = discord_homework.group_id
        )
    );

commit;

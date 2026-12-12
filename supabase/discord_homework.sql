begin;

create table public.discord_homework (
    group_id uuid not null references public.groups (id) on delete cascade,
    message_id text not null check (message_id ~ '^[0-9]{1,20}$'),
    guild_id text not null check (guild_id ~ '^[0-9]{1,20}$'),
    channel_id text not null check (channel_id ~ '^[0-9]{1,20}$'),
    content text not null,
    attachment_names text[] not null default '{}',
    posted_at timestamptz not null,
    primary key (group_id, message_id)
);

create index discord_homework_recent_idx
    on public.discord_homework (posted_at desc, message_id desc);

create table public.discord_homework_cursors (
    group_id uuid not null references public.groups (id) on delete cascade,
    channel_id text not null check (channel_id ~ '^[0-9]{1,20}$'),
    last_message_id text not null check (last_message_id ~ '^[0-9]{1,20}$'),
    primary key (group_id, channel_id)
);

alter table public.discord_homework enable row level security;
alter table public.discord_homework_cursors enable row level security;

revoke all on public.discord_homework, public.discord_homework_cursors
    from public, anon, authenticated, service_role;
grant select on public.discord_homework to authenticated;
grant select, insert on public.discord_homework to service_role;
grant select, insert, update on public.discord_homework_cursors to service_role;

create policy "Users read homework for visible groups"
    on public.discord_homework
    for select to authenticated
    using (exists (
        select 1 from public.groups
        where groups.id = discord_homework.group_id
    ));

commit;

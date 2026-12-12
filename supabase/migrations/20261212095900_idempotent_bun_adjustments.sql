-- Apply before deploying the client that calls adjust_group_buns_once.
-- The legacy RPC remains available for already installed clients.
begin;

create table private.bun_adjustment_operations (
    actor_id uuid not null references auth.users (id) on delete cascade,
    operation_id uuid not null,
    group_id uuid not null,
    student_id uuid not null,
    delta integer not null check (delta <> 0),
    result_balance integer check (result_balance >= 0),
    created_at timestamptz not null default now(),
    primary key (actor_id, operation_id)
);

alter table private.bun_adjustment_operations enable row level security;
revoke all on private.bun_adjustment_operations from public, anon, authenticated, service_role;

create function public.adjust_group_buns_once(
    p_group_id uuid, p_student_id uuid, p_delta integer, p_operation_id uuid
)
returns table (student_id uuid, balance integer)
language plpgsql security definer set search_path = ''
as $$
declare
    v_actor uuid := (select auth.uid());
    v_operation private.bun_adjustment_operations%rowtype;
    v_balance integer;
begin
    if v_actor is null or not exists (
        select 1 from public.groups g where g.id = p_group_id and g.teacher_id = v_actor
    ) then
        raise exception 'bun_access_denied' using errcode = '42501';
    end if;
    if p_operation_id is null or p_student_id is null or p_delta is null or p_delta = 0 then
        raise exception 'invalid_bun_operation' using errcode = '22023';
    end if;

    -- A concurrent request with the same key waits for the first transaction.
    -- Both the receipt and balance update commit together, or both roll back.
    insert into private.bun_adjustment_operations (actor_id, operation_id, group_id, student_id, delta)
    values (v_actor, p_operation_id, p_group_id, p_student_id, p_delta)
    on conflict do nothing;

    if not found then
        select o.* into strict v_operation from private.bun_adjustment_operations o
        where o.actor_id = v_actor and o.operation_id = p_operation_id;
        if v_operation.group_id <> p_group_id or v_operation.student_id <> p_student_id
            or v_operation.delta <> p_delta then
            raise exception 'bun_operation_mismatch' using errcode = '22023';
        end if;
        return query select v_operation.student_id, v_operation.result_balance;
        return;
    end if;

    update public.group_memberships m
    set bun_balance = (m.bun_balance::bigint + p_delta)::integer
    where m.group_id = p_group_id and m.student_id = p_student_id
        and exists (select 1 from public.groups g where g.id = m.group_id and g.teacher_id = v_actor)
        and m.bun_balance::bigint + p_delta between 0 and 2147483647
    returning m.bun_balance into v_balance;
    if not found then
        raise exception 'bun_balance_cannot_be_changed' using errcode = '22023';
    end if;

    update private.bun_adjustment_operations o set result_balance = v_balance
    where o.actor_id = v_actor and o.operation_id = p_operation_id;
    return query select p_student_id, v_balance;
end;
$$;

revoke all on function public.adjust_group_buns_once(uuid, uuid, integer, uuid)
    from public, anon, authenticated, service_role;
grant execute on function public.adjust_group_buns_once(uuid, uuid, integer, uuid) to authenticated;
notify pgrst, 'reload schema';

commit;

-- Apply in the Supabase SQL editor. owner_id uses the same type as users.id.
do $$
declare
    id_type text;
begin
    select format_type(a.atttypid, a.atttypmod) into id_type
    from pg_attribute a
    join pg_class c on c.oid = a.attrelid
    join pg_namespace n on n.oid = c.relnamespace
    where n.nspname = 'public' and c.relname = 'users' and a.attname = 'id' and not a.attisdropped;

    if id_type is null then
        raise exception 'public.users.id was not found';
    end if;

    execute format(
        'create table if not exists public.requests (
            id uuid primary key default gen_random_uuid(),
            owner_id %s not null references public.users (id) on delete cascade,
            title text not null,
            description text not null,
            course_code text,
            max_budget_cents bigint check (max_budget_cents >= 0),
            needed_by timestamptz,
            expires_at timestamptz not null,
            status text not null default ''ACTIVE'' check (status in (''ACTIVE'', ''CLOSED'', ''FULFILLED'', ''EXPIRED'')),
            created_at timestamptz not null default now(),
            updated_at timestamptz not null default now()
        )',
        id_type
    );
end $$;

alter table public.requests enable row level security;

grant select, insert, update, delete on table public.requests to service_role;

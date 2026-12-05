alter table public.listings enable row level security;
alter table public.listing_photos enable row level security;

grant select, insert, update, delete on table public.listings to service_role;
grant select, insert, update, delete on table public.listing_photos to service_role;
-- ============================================================================
-- X FLOX — Supabase Realtime Social, Chat, Username, Block & Follow Notifications
-- Run this entire script ONCE inside:
--   Supabase Dashboard -> SQL Editor -> New Query -> Paste -> Run
--
-- Firebase RTDB stays dedicated to Audio/Video Call signaling (calls, liveRooms).
-- Everything below runs in real time via Supabase Postgres + Realtime WebSockets.
-- ============================================================================

-- 1) Profiles & Unique Usernames
create table if not exists public.profiles (
  id text primary key,
  username text not null default '',
  display_name text not null default '',
  email text not null default '',
  photo_url text not null default '',
  bio text not null default '',
  short_code text not null default '',
  account_type text not null default 'Personal',
  is_suspended boolean not null default false,
  followers_count bigint not null default 0,
  face_verified boolean not null default false,
  fcm_token text not null default '',
  username_change_month text not null default '',
  username_change_count integer not null default 0,
  extra_username_credits integer not null default 0,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.profiles
  add column if not exists followers_count bigint not null default 0;

-- Enforce unique case-insensitive @username (ignores blank placeholder usernames)
create unique index if not exists idx_profiles_username_unique
  on public.profiles (lower(username))
  where username <> '';

-- 2) Follows (Following / Followers / Follow-Back)
create table if not exists public.follows (
  follower_id text not null,
  following_id text not null,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (follower_id, following_id),
  check (follower_id <> following_id)
);

create index if not exists idx_follows_following_id on public.follows (following_id);
create index if not exists idx_follows_follower_id on public.follows (follower_id);

-- 3) Blocks (Instagram-style mutual restriction)
create table if not exists public.blocks (
  blocker_id text not null,
  blocked_id text not null,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);

create index if not exists idx_blocks_blocked_id on public.blocks (blocked_id);

-- Helper: returns true if either user has blocked the other
create or replace function public.is_blocked_between(user_a text, user_b text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.blocks b
    where (b.blocker_id = user_a and b.blocked_id = user_b)
       or (b.blocker_id = user_b and b.blocked_id = user_a)
  );
$$;

-- 4) Real-Time Chat Messages
create table if not exists public.messages (
  id text primary key,
  chat_id text not null,
  sender_id text not null,
  receiver_id text not null,
  text text not null default '',
  image_url text not null default '',
  audio_url text not null default '',
  audio_duration_sec integer not null default 0,
  video_url text not null default '',
  reply_to_id text not null default '',
  reply_to_text text not null default '',
  poll_question text not null default '',
  poll_options jsonb not null default '[]'::jsonb,
  poll_votes jsonb not null default '{}'::jsonb,
  reactions jsonb not null default '{}'::jsonb,
  pinned boolean not null default false,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  expires_at bigint not null default 0
);

create index if not exists idx_messages_chat_created on public.messages (chat_id, created_at);
create index if not exists idx_messages_receiver_created on public.messages (receiver_id, created_at desc);

-- 5) Real-Time Social Notifications (Follow, Follow Back, etc.)
create table if not exists public.notifications (
  id text primary key,
  recipient_id text not null,
  actor_id text not null,
  actor_name text not null default '',
  actor_handle text not null default '',
  actor_photo_url text not null default '',
  type text not null default 'follow',
  title text not null default '',
  body text not null default '',
  is_read boolean not null default false,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_notifications_recipient_created
  on public.notifications (recipient_id, created_at desc);

-- ============================================================================
-- TRIGGERS (Instagram-style Block + Automatic Real-Time Follow Notifications)
-- ============================================================================

-- When A blocks B -> automatically remove follows in both directions (like Instagram)
create or replace function public.handle_block_insert()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  delete from public.follows
  where (follower_id = new.blocker_id and following_id = new.blocked_id)
     or (follower_id = new.blocked_id and following_id = new.blocker_id);
  return new;
end;
$$;

drop trigger if exists trg_blocks_remove_follows on public.blocks;
create trigger trg_blocks_remove_follows
  after insert on public.blocks
  for each row execute function public.handle_block_insert();

-- When A follows B -> automatically create a real-time follow/follow_back notification for B
create or replace function public.handle_follow_insert_notification()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_actor_name text := '';
  v_actor_handle text := '';
  v_actor_photo text := '';
  v_is_follow_back boolean := false;
  v_type text := 'follow';
  v_title text := '';
  v_body text := '';
  v_notif_id text := 'follow_' || new.follower_id || '_' || new.following_id || '_' || (extract(epoch from now()) * 1000)::bigint::text;
begin
  -- Do not notify if blocked
  if public.is_blocked_between(new.follower_id, new.following_id) then
    return new;
  end if;

  select coalesce(nullif(display_name, ''), nullif(username, ''), 'Someone'),
         coalesce(username, ''),
         coalesce(photo_url, '')
    into v_actor_name, v_actor_handle, v_actor_photo
  from public.profiles
  where id = new.follower_id;

  select exists (
    select 1 from public.follows
    where follower_id = new.following_id
      and following_id = new.follower_id
  ) into v_is_follow_back;

  if v_is_follow_back then
    v_type := 'follow_back';
    v_title := v_actor_name || ' followed you back!';
    v_body := case when v_actor_handle <> '' then '@' || v_actor_handle || ' • You can now chat & call' else 'You can now chat & call' end;
  else
    v_type := 'follow';
    v_title := v_actor_name || ' started following you';
    v_body := case when v_actor_handle <> '' then '@' || v_actor_handle || ' • Tap to follow back' else 'Tap to follow back' end;
  end if;

  insert into public.notifications (
    id, recipient_id, actor_id, actor_name, actor_handle, actor_photo_url,
    type, title, body, is_read, created_at
  ) values (
    v_notif_id,
    new.following_id,
    new.follower_id,
    coalesce(v_actor_name, 'Someone'),
    coalesce(v_actor_handle, ''),
    coalesce(v_actor_photo, ''),
    v_type,
    v_title,
    v_body,
    false,
    (extract(epoch from now()) * 1000)::bigint
  );

  return new;
end;
$$;

drop trigger if exists trg_follows_notify on public.follows;
create trigger trg_follows_notify
  after insert on public.follows
  for each row execute function public.handle_follow_insert_notification();

-- ============================================================================
-- ROW LEVEL SECURITY (RLS)
-- ============================================================================

alter table public.profiles enable row level security;
alter table public.follows enable row level security;
alter table public.blocks enable row level security;
alter table public.messages enable row level security;
alter table public.notifications enable row level security;

-- Profiles: authenticated users can read all; insert/update only their own
drop policy if exists "profiles_select_auth" on public.profiles;
create policy "profiles_select_auth" on public.profiles
  for select using (auth.role() = 'authenticated');

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
  for insert with check (auth.uid()::text = id);

drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
  for update using (auth.uid()::text = id)
  with check (auth.uid()::text = id);

-- Follows: authenticated users can read; only follower can insert/delete (blocked users cannot follow)
drop policy if exists "follows_select_auth" on public.follows;
create policy "follows_select_auth" on public.follows
  for select using (auth.role() = 'authenticated');

drop policy if exists "follows_insert_own" on public.follows;
create policy "follows_insert_own" on public.follows
  for insert with check (
    auth.uid()::text = follower_id
    and not public.is_blocked_between(follower_id, following_id)
  );

drop policy if exists "follows_delete_own" on public.follows;
create policy "follows_delete_own" on public.follows
  for delete using (auth.uid()::text = follower_id);

-- Blocks: users can see blocks involving themselves; only blocker can insert/delete
drop policy if exists "blocks_select_involved" on public.blocks;
create policy "blocks_select_involved" on public.blocks
  for select using (auth.uid()::text = blocker_id or auth.uid()::text = blocked_id);

drop policy if exists "blocks_insert_own" on public.blocks;
create policy "blocks_insert_own" on public.blocks
  for insert with check (auth.uid()::text = blocker_id);

drop policy if exists "blocks_delete_own" on public.blocks;
create policy "blocks_delete_own" on public.blocks
  for delete using (auth.uid()::text = blocker_id);

-- Messages: only sender/receiver can read; INSERT STRICTLY BLOCKED if either user blocked the other!
drop policy if exists "messages_select_participant" on public.messages;
create policy "messages_select_participant" on public.messages
  for select using (auth.uid()::text = sender_id or auth.uid()::text = receiver_id);

drop policy if exists "messages_insert_unblocked" on public.messages;
create policy "messages_insert_unblocked" on public.messages
  for insert with check (
    auth.uid()::text = sender_id
    and not public.is_blocked_between(sender_id, receiver_id)
  );

drop policy if exists "messages_update_participant" on public.messages;
create policy "messages_update_participant" on public.messages
  for update using (auth.uid()::text = sender_id or auth.uid()::text = receiver_id);

drop policy if exists "messages_delete_participant" on public.messages;
create policy "messages_delete_participant" on public.messages
  for delete using (auth.uid()::text = sender_id or auth.uid()::text = receiver_id);

-- Notifications: only recipient reads/updates/deletes; actors can also insert for another user if unblocked
drop policy if exists "notifications_select_recipient" on public.notifications;
create policy "notifications_select_recipient" on public.notifications
  for select using (auth.uid()::text = recipient_id);

drop policy if exists "notifications_insert_actor" on public.notifications;
create policy "notifications_insert_actor" on public.notifications
  for insert with check (
    auth.uid()::text = actor_id
    and not public.is_blocked_between(actor_id, recipient_id)
  );

drop policy if exists "notifications_update_recipient" on public.notifications;
create policy "notifications_update_recipient" on public.notifications
  for update using (auth.uid()::text = recipient_id);

drop policy if exists "notifications_delete_recipient" on public.notifications;
create policy "notifications_delete_recipient" on public.notifications
  for delete using (auth.uid()::text = recipient_id);

-- ============================================================================
-- ENABLE SUPABASE REALTIME (REPLICA IDENTITY FULL for DELETE payloads)
-- ============================================================================

alter table public.profiles replica identity full;
alter table public.follows replica identity full;
alter table public.blocks replica identity full;
alter table public.messages replica identity full;
alter table public.notifications replica identity full;

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'profiles'
  ) then
    alter publication supabase_realtime add table public.profiles;
  end if;
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'follows'
  ) then
    alter publication supabase_realtime add table public.follows;
  end if;
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'blocks'
  ) then
    alter publication supabase_realtime add table public.blocks;
  end if;
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'messages'
  ) then
    alter publication supabase_realtime add table public.messages;
  end if;
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'notifications'
  ) then
    alter publication supabase_realtime add table public.notifications;
  end if;
end $$;

-- ============================================================================
-- FEATURE 2: REAL-TIME ONLINE & LIVE LAST SEEN PRESENCE
-- ============================================================================

alter table public.profiles
  add column if not exists is_online boolean not null default false,
  add column if not exists last_seen bigint not null default 0;

-- ============================================================================
-- FEATURE 3: 20,000-MIN DUAL-PROVIDER CALL USAGE (AGORA + ZEGOCLOUD)
-- ============================================================================

create table if not exists public.call_usage (
  month_key text primary key,
  used_minutes integer not null default 0,
  updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.call_usage enable row level security;

drop policy if exists "call_usage_select_auth" on public.call_usage;
create policy "call_usage_select_auth"
  on public.call_usage for select
  to authenticated
  using (true);

create or replace function public.add_call_minutes(mins integer)
returns void
language plpgsql
security definer
as $$
declare
  v_month text := to_char(now() at time zone 'UTC', 'YYYY-MM');
  v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
  insert into public.call_usage (month_key, used_minutes, updated_at)
  values (v_month, greatest(1, coalesce(mins, 1)), v_now)
  on conflict (month_key) do update
    set used_minutes = public.call_usage.used_minutes + greatest(1, coalesce(mins, 1)),
        updated_at = v_now;
end;
$$;

grant execute on function public.add_call_minutes(integer) to authenticated;

-- ============================================================================
-- FEATURE 5: MINI STORE (my_apps) & STORAGE BUCKET (store_assets)
-- Strictly writable ONLY by arshfaris23@gmail.com
-- ============================================================================

create table if not exists public.my_apps (
  id text primary key,
  name text not null,
  tagline text not null default '',
  description text not null default '',
  version_name text not null default '1.0.0',
  file_size text not null default '',
  category text not null default 'App',
  rating_label text not null default '5.0',
  icon_url text not null default '',
  apk_url text not null default '',
  download_url text not null default '',
  package_name text not null default '',
  screenshot_urls jsonb not null default '[]'::jsonb,
  updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.my_apps
  add column if not exists download_url text not null default '';

alter table public.my_apps enable row level security;

drop policy if exists "my_apps_read_all" on public.my_apps;
create policy "my_apps_read_all"
  on public.my_apps for select
  to anon, authenticated
  using (true);

drop policy if exists "my_apps_admin_write" on public.my_apps;
create policy "my_apps_admin_write"
  on public.my_apps for all
  to authenticated
  using (lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com')
  with check (lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com');

alter table public.my_apps replica identity full;
do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'my_apps'
  ) then
    alter publication supabase_realtime add table public.my_apps;
  end if;
end $$;

insert into storage.buckets (id, name, public)
values ('store_assets', 'store_assets', true)
on conflict (id) do update set public = true;

drop policy if exists "store_assets_public_read" on storage.objects;
create policy "store_assets_public_read"
  on storage.objects for select
  to anon, authenticated
  using (bucket_id = 'store_assets');

drop policy if exists "store_assets_admin_upload" on storage.objects;
create policy "store_assets_admin_upload"
  on storage.objects for insert
  to authenticated
  with check (
    bucket_id = 'store_assets'
    and lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com'
  );

drop policy if exists "store_assets_admin_delete" on storage.objects;
create policy "store_assets_admin_delete"
  on storage.objects for delete
  to authenticated
  using (
    bucket_id = 'store_assets'
    and lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com'
  );

-- ============================================================================
-- VIP Yellow Tick, AI Image Quota, Reports & Admin Dirty-Chat Cleaner
-- ============================================================================
alter table public.profiles
  add column if not exists vip_until bigint not null default 0;

alter table public.profiles
  add column if not exists ai_images_used integer not null default 0;

create table if not exists public.vip_ad_logs (
  id uuid primary key default gen_random_uuid(),
  user_id text not null,
  granted_hours integer not null default 24,
  created_at bigint not null default (floor(extract(epoch from now()) * 1000))::bigint
);

alter table public.vip_ad_logs enable row level security;

drop policy if exists "vip_ad_logs_read_own_or_admin" on public.vip_ad_logs;
create policy "vip_ad_logs_read_own_or_admin"
  on public.vip_ad_logs for select
  to authenticated
  using (
    user_id = auth.uid()::text
    or lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com'
  );

drop policy if exists "vip_ad_logs_insert_own" on public.vip_ad_logs;
create policy "vip_ad_logs_insert_own"
  on public.vip_ad_logs for insert
  to authenticated
  with check (user_id = auth.uid()::text);

-- Rewarded Ad VIP Tick RPC: 1st ad today = 24h, 2nd ad today = 48h, 3rd+ daily ads = 24h each
create or replace function public.grant_vip_tick(p_user_id text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_now_ms bigint := (floor(extract(epoch from now()) * 1000))::bigint;
  v_start_of_day_ms bigint := (floor(extract(epoch from date_trunc('day', now() at time zone 'UTC')) * 1000))::bigint;
  v_ads_today integer := 0;
  v_hours integer := 24;
  v_current_vip bigint := 0;
  v_new_vip bigint := 0;
begin
  select count(*)::integer into v_ads_today
  from public.vip_ad_logs
  where user_id = p_user_id
    and created_at >= v_start_of_day_ms;

  if v_ads_today = 1 then
    v_hours := 48;
  else
    v_hours := 24;
  end if;

  select coalesce(vip_until, 0) into v_current_vip
  from public.profiles
  where id = p_user_id;

  v_new_vip := greatest(v_now_ms, coalesce(v_current_vip, 0)) + (v_hours::bigint * 3600000);

  update public.profiles
  set vip_until = v_new_vip,
      updated_at = v_now_ms
  where id = p_user_id;

  insert into public.vip_ad_logs (user_id, granted_hours, created_at)
  values (p_user_id, v_hours, v_now_ms);

  return jsonb_build_object(
    'user_id', p_user_id,
    'granted_hours', v_hours,
    'ads_today', v_ads_today + 1,
    'vip_until', v_new_vip
  );
end;
$$;

grant execute on function public.grant_vip_tick(text) to authenticated;

create table if not exists public.user_reports (
  id text primary key,
  reporter_uid text not null default '',
  reported_uid text not null,
  reason text not null default 'Abusive chat',
  details text not null default '',
  created_at bigint not null default (floor(extract(epoch from now()) * 1000))::bigint
);

alter table public.user_reports enable row level security;

drop policy if exists "user_reports_insert_authenticated" on public.user_reports;
create policy "user_reports_insert_authenticated"
  on public.user_reports for insert
  to authenticated
  with check (true);

drop policy if exists "user_reports_admin_read_delete" on public.user_reports;
create policy "user_reports_admin_read_delete"
  on public.user_reports for all
  to authenticated
  using (lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com')
  with check (lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com');

-- Strict admin-only message deletion for 1-click Abusive Chat Cleaner
drop policy if exists "messages_admin_delete_all" on public.messages;
create policy "messages_admin_delete_all"
  on public.messages for delete
  to authenticated
  using (lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com');



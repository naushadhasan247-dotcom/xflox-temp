-- ============================================================================
-- X FLOX — Admin Dashboard, Real-Time User Activity & Ban Security (RLS)
-- Run this script in:
--   Supabase Dashboard -> SQL Editor -> New Query -> Paste -> Run
--
-- Features enabled by this script:
--   1. Adds `is_banned` column on `public.profiles` (synced with `is_suspended`)
--   2. Strict RLS + trigger so ONLY `arshfaris23@gmail.com` can Ban / Unban users
--   3. Allows `arshfaris23@gmail.com` real-time read access to messages, follows,
--      blocks, and profiles for the live Admin Dashboard
--   4. Blocks banned users from sending messages or following anyone
-- ============================================================================

-- 1) Ensure `is_banned` and `is_suspended` exist on public.profiles
alter table public.profiles
  add column if not exists is_banned boolean not null default false;

alter table public.profiles
  add column if not exists is_suspended boolean not null default false;

alter table public.profiles
  add column if not exists followers_count bigint not null default 0;

-- Backfill so both flags match initially
update public.profiles
set is_banned = (coalesce(is_banned, false) or coalesce(is_suspended, false)),
    is_suspended = (coalesce(is_banned, false) or coalesce(is_suspended, false)),
    followers_count = greatest(0, coalesce(followers_count, 0));

create index if not exists idx_profiles_is_banned on public.profiles (is_banned);

-- 2) Admin identity check function (strictly arshfaris23@gmail.com)
create or replace function public.is_xflox_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select lower(coalesce(auth.jwt() ->> 'email', '')) = 'arshfaris23@gmail.com';
$$;

-- Helper: check if a user is currently banned
create or replace function public.is_user_banned(target_uid text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.profiles p
    where p.id = target_uid
      and (coalesce(p.is_banned, false) or coalesce(p.is_suspended, false))
  );
$$;

-- 3) Database Trigger: Prevent anyone except arshfaris23@gmail.com from changing ban status or followers_count
create or replace function public.enforce_admin_only_ban_update()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if (new.is_banned is distinct from old.is_banned)
     or (new.is_suspended is distinct from old.is_suspended) then
    if not public.is_xflox_admin() then
      raise exception 'Only Admin (arshfaris23@gmail.com) can modify ban status'
        using errcode = '42501';
    end if;

    -- Keep is_banned and is_suspended synchronized
    if new.is_banned is distinct from old.is_banned then
      new.is_suspended := new.is_banned;
    elsif new.is_suspended is distinct from old.is_suspended then
      new.is_banned := new.is_suspended;
    end if;
  end if;

  if (new.followers_count is distinct from old.followers_count) then
    if not public.is_xflox_admin() then
      raise exception 'Only Admin (arshfaris23@gmail.com) can modify followers_count'
        using errcode = '42501';
    end if;
    new.followers_count := greatest(0, coalesce(new.followers_count, 0));
  end if;

  return new;
end;
$$;

drop trigger if exists trg_profiles_admin_only_ban on public.profiles;
create trigger trg_profiles_admin_only_ban
  before update on public.profiles
  for each row execute function public.enforce_admin_only_ban_update();

-- Also prevent normal users from inserting themselves pre-banned or spoofing followers_count
create or replace function public.enforce_safe_profile_insert()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if not public.is_xflox_admin() then
    new.is_banned := false;
    new.is_suspended := false;
    new.followers_count := 0;
  else
    new.followers_count := greatest(0, coalesce(new.followers_count, 0));
  end if;
  return new;
end;
$$;

drop trigger if exists trg_profiles_safe_insert on public.profiles;
create trigger trg_profiles_safe_insert
  before insert on public.profiles
  for each row execute function public.enforce_safe_profile_insert();

-- ============================================================================
-- 4) STRICT ROW LEVEL SECURITY (RLS) POLICIES FOR ADMIN DASHBOARD
-- ============================================================================

-- Profiles: own updates (non-ban fields) OR Admin (arshfaris23@gmail.com) can update anyone
drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
  for update
  using (auth.uid()::text = id)
  with check (auth.uid()::text = id);

drop policy if exists "profiles_admin_ban_update" on public.profiles;
create policy "profiles_admin_ban_update" on public.profiles
  for update
  using (public.is_xflox_admin())
  with check (public.is_xflox_admin());

-- Messages: participants can read their own, Admin can read ALL for User Activity; banned users cannot send
drop policy if exists "messages_select_participant" on public.messages;
create policy "messages_select_participant" on public.messages
  for select
  using (
    auth.uid()::text = sender_id
    or auth.uid()::text = receiver_id
    or public.is_xflox_admin()
  );

drop policy if exists "messages_insert_unblocked" on public.messages;
create policy "messages_insert_unblocked" on public.messages
  for insert
  with check (
    auth.uid()::text = sender_id
    and not public.is_user_banned(sender_id)
    and not public.is_blocked_between(sender_id, receiver_id)
  );

-- Follows: banned users cannot follow
drop policy if exists "follows_insert_own" on public.follows;
create policy "follows_insert_own" on public.follows
  for insert
  with check (
    auth.uid()::text = follower_id
    and not public.is_user_banned(follower_id)
    and not public.is_blocked_between(follower_id, following_id)
  );

-- Blocks: involved users can read their own, Admin can read ALL blocks for "Who Blocked Whom"
drop policy if exists "blocks_select_involved" on public.blocks;
create policy "blocks_select_involved" on public.blocks
  for select
  using (
    auth.uid()::text = blocker_id
    or auth.uid()::text = blocked_id
    or public.is_xflox_admin()
  );

-- Ensure Realtime streams full row updates (especially is_banned changes!)
alter table public.profiles replica identity full;
alter table public.follows replica identity full;
alter table public.blocks replica identity full;
alter table public.messages replica identity full;
alter table public.notifications replica identity full;

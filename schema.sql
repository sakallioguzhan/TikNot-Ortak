-- TikNot Ortak — Supabase Veritabanı Şeması
-- SQL Editor > New Query içine yapıştırıp Run butonuna bas.

CREATE TABLE IF NOT EXISTS public.shared_tasks (
    id TEXT PRIMARY KEY,
    room_code TEXT NOT NULL,
    title TEXT NOT NULL,
    note TEXT NOT NULL DEFAULT '',
    assignee TEXT NOT NULL DEFAULT 'BOTH' CHECK (assignee IN ('A', 'B', 'BOTH')),
    category TEXT NOT NULL DEFAULT 'genel' CHECK (category IN ('genel', 'market', 'rutin')),
    created_by TEXT NOT NULL DEFAULT 'A' CHECK (created_by IN ('A', 'B')),
    is_done BOOLEAN NOT NULL DEFAULT FALSE,
    reminder_time_millis BIGINT,
    updated_at BIGINT NOT NULL,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_shared_tasks_room
    ON public.shared_tasks (room_code, deleted, is_done);

ALTER TABLE public.shared_tasks ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "room_header_access" ON public.shared_tasks;

CREATE POLICY "room_header_access"
    ON public.shared_tasks
    FOR ALL
    TO anon, authenticated
    USING (
        room_code = COALESCE(
            current_setting('request.headers', true)::json->>'x-room-code',
            ''
        )
    )
    WITH CHECK (
        room_code = COALESCE(
            current_setting('request.headers', true)::json->>'x-room-code',
            ''
        )
    );

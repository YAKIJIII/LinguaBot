-- LinguaBot initial schema, draft for PostgreSQL. Run on a new database.
BEGIN;
CREATE TABLE users (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 login text NOT NULL UNIQUE,
 password_hash text NOT NULL
);
CREATE TABLE learning_profiles (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 language text NOT NULL CHECK (language IN ('en','es','de')),
 level text NOT NULL DEFAULT 'A1' CHECK (level IN ('A1','A2','B1','B2','C1')),
 provisional boolean NOT NULL DEFAULT true,
 last_activity_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(user_id,language), UNIQUE(id,language)
);
CREATE TABLE topics (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 language text NOT NULL CHECK (language IN ('en','es','de')),
 title text NOT NULL, UNIQUE(language,title), UNIQUE(id,language)
);
CREATE TABLE words (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 language text NOT NULL CHECK (language IN ('en','es','de')),
 lemma text NOT NULL, translation text NOT NULL,
 level_mask jsonb NOT NULL CHECK (level_mask IN (
 '[0,0,0,0,1]','[0,0,0,1,0]','[0,0,0,1,1]','[0,0,1,0,0]','[0,0,1,0,1]','[0,0,1,1,0]','[0,0,1,1,1]',
 '[0,1,0,0,0]','[0,1,0,0,1]','[0,1,0,1,0]','[0,1,0,1,1]','[0,1,1,0,0]','[0,1,1,0,1]','[0,1,1,1,0]','[0,1,1,1,1]',
 '[1,0,0,0,0]','[1,0,0,0,1]','[1,0,0,1,0]','[1,0,0,1,1]','[1,0,1,0,0]','[1,0,1,0,1]','[1,0,1,1,0]','[1,0,1,1,1]',
 '[1,1,0,0,0]','[1,1,0,0,1]','[1,1,0,1,0]','[1,1,0,1,1]','[1,1,1,0,0]','[1,1,1,0,1]','[1,1,1,1,0]','[1,1,1,1,1]')),
 metadata jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(metadata)='object'),
 UNIQUE(language,lemma,translation), UNIQUE(id,language)
);
CREATE TABLE dialogue_sessions (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 profile_id bigint NOT NULL REFERENCES learning_profiles(id) ON DELETE CASCADE,
 topic_id bigint REFERENCES topics(id) ON DELETE SET NULL,
 started_at timestamptz NOT NULL DEFAULT now(), ended_at timestamptz,
 CHECK(ended_at IS NULL OR ended_at >= started_at)
);
CREATE TABLE messages (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 session_id bigint NOT NULL REFERENCES dialogue_sessions(id) ON DELETE CASCADE,
 request_id uuid NOT NULL, role text NOT NULL CHECK(role IN ('user','assistant')),
 text text NOT NULL CHECK(length(text)>0), payload jsonb NOT NULL DEFAULT '{}',
 created_at timestamptz NOT NULL DEFAULT now(), UNIQUE(session_id,request_id,role)
);
CREATE TABLE mistakes (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 profile_id bigint NOT NULL REFERENCES learning_profiles(id) ON DELETE CASCADE,
 category text NOT NULL, original text NOT NULL, corrected text NOT NULL, explanation text NOT NULL,
 count integer NOT NULL DEFAULT 1 CHECK(count>0),
 review_count integer NOT NULL DEFAULT 0 CHECK(review_count>=0),
 review_error_count integer NOT NULL DEFAULT 0 CHECK(review_error_count BETWEEN 0 AND review_count),
 success_streak integer NOT NULL DEFAULT 0 CHECK(success_streak BETWEEN 0 AND review_count),
 next_review_at date NOT NULL DEFAULT ((now() AT TIME ZONE 'UTC')::date),
 UNIQUE(profile_id,category,corrected), UNIQUE(id,profile_id)
);
CREATE TABLE progress (
 profile_id bigint PRIMARY KEY REFERENCES learning_profiles(id) ON DELETE CASCADE,
 state jsonb NOT NULL DEFAULT '{"word_ids":[],"times_repeated":[],"error_counts":[],"next_review_at":[],"success_streaks":[]}',
 CHECK (state ?& ARRAY['word_ids','times_repeated','error_counts','next_review_at','success_streaks']),
 CHECK (CASE WHEN jsonb_typeof(state->'word_ids')='array' AND jsonb_typeof(state->'times_repeated')='array'
  AND jsonb_typeof(state->'error_counts')='array' AND jsonb_typeof(state->'next_review_at')='array'
  AND jsonb_typeof(state->'success_streaks')='array' THEN
  jsonb_array_length(state->'word_ids')=jsonb_array_length(state->'times_repeated') AND
  jsonb_array_length(state->'word_ids')=jsonb_array_length(state->'error_counts') AND
  jsonb_array_length(state->'word_ids')=jsonb_array_length(state->'next_review_at') AND
  jsonb_array_length(state->'word_ids')=jsonb_array_length(state->'success_streaks') ELSE false END)
);
CREATE TABLE exercises (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 profile_id bigint NOT NULL REFERENCES learning_profiles(id) ON DELETE CASCADE,
 word_id bigint REFERENCES words(id), mistake_id bigint,
 type text NOT NULL CHECK(type IN ('word','mistake')),
 prompt text NOT NULL, accepted_answers jsonb NOT NULL,
 due_at date NOT NULL, status text NOT NULL DEFAULT 'pending' CHECK(status IN ('pending','completed')),
 CHECK ((word_id IS NOT NULL AND mistake_id IS NULL AND type='word') OR (word_id IS NULL AND mistake_id IS NOT NULL AND type='mistake')),
 CHECK (CASE WHEN jsonb_typeof(accepted_answers)='array' THEN jsonb_array_length(accepted_answers)>0 ELSE false END),
 FOREIGN KEY(mistake_id,profile_id) REFERENCES mistakes(id,profile_id) ON DELETE CASCADE,
 UNIQUE(id,profile_id)
);
CREATE TABLE attempts (
 id uuid PRIMARY KEY, exercise_id bigint NOT NULL UNIQUE REFERENCES exercises(id) ON DELETE CASCADE,
 answer text NOT NULL, correct boolean NOT NULL, result jsonb NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE achievements (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 code text NOT NULL UNIQUE, title text NOT NULL
);
CREATE TABLE earned_achievements (
 profile_id bigint NOT NULL REFERENCES learning_profiles(id) ON DELETE CASCADE,
 achievement_id bigint NOT NULL REFERENCES achievements(id),
 earned_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY(profile_id,achievement_id)
);
CREATE TABLE notifications (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 profile_id bigint NOT NULL REFERENCES learning_profiles(id) ON DELETE CASCADE,
 exercise_id bigint NOT NULL,
 kind text NOT NULL CHECK(kind IN ('daily','inactivity')),
 day date NOT NULL, created_at timestamptz NOT NULL DEFAULT now(), read_at timestamptz,
 FOREIGN KEY(exercise_id,profile_id) REFERENCES exercises(id,profile_id) ON DELETE CASCADE,
 UNIQUE(profile_id,day)
);
CREATE INDEX words_language_idx ON words(language);
CREATE INDEX sessions_profile_idx ON dialogue_sessions(profile_id,started_at);
CREATE INDEX messages_session_idx ON messages(session_id,created_at,id);
CREATE INDEX mistakes_due_idx ON mistakes(profile_id,next_review_at);
CREATE INDEX exercises_due_idx ON exercises(profile_id,status,due_at);
INSERT INTO achievements(code,title) VALUES ('FIRST_EXERCISE','Первое упражнение'),('TEN_WORDS','Десять освоенных слов'),('TEN_REVIEWS','Десять повторений');
COMMIT;

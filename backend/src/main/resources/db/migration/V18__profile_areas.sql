-- UI simplification: each user picks which areas of DayOra they use.
ALTER TABLE user_profiles
    ADD COLUMN areas VARCHAR(100) NOT NULL DEFAULT 'STUDY,WORK,PERSONAL,MONEY';

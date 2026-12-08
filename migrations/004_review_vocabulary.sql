-- Additional demonstration vocabulary and phrases for inactivity reminders.
BEGIN;
INSERT INTO words(language,lemma,translation,level_mask) VALUES
('en','water','вода','[1,1,0,0,0]'),('en','bread','хлеб','[1,1,0,0,0]'),('en','friend','друг','[1,1,0,0,0]'),('en','house','дом','[1,1,0,0,0]'),('en','book','книга','[1,1,0,0,0]'),('en','school','школа','[1,1,0,0,0]'),('en','city','город','[1,1,0,0,0]'),('en','tea','чай','[1,1,0,0,0]'),
('es','agua','вода','[1,1,0,0,0]'),('es','pan','хлеб','[1,1,0,0,0]'),('es','amigo','друг','[1,1,0,0,0]'),('es','casa','дом','[1,1,0,0,0]'),('es','libro','книга','[1,1,0,0,0]'),('es','escuela','школа','[1,1,0,0,0]'),('es','ciudad','город','[1,1,0,0,0]'),('es','té','чай','[1,1,0,0,0]'),
('de','Wasser','вода','[1,1,0,0,0]'),('de','Brot','хлеб','[1,1,0,0,0]'),('de','Freund','друг','[1,1,0,0,0]'),('de','Haus','дом','[1,1,0,0,0]'),('de','Buch','книга','[1,1,0,0,0]'),('de','Schule','школа','[1,1,0,0,0]'),('de','Stadt','город','[1,1,0,0,0]'),('de','Tee','чай','[1,1,0,0,0]')
ON CONFLICT(language,lemma,translation) DO NOTHING;
INSERT INTO words(language,lemma,translation,level_mask,metadata) VALUES
('en','Good morning','Доброе утро','[1,1,0,0,0]','{"kind":"phrase"}'),('en','Thank you','Спасибо','[1,1,0,0,0]','{"kind":"phrase"}'),
('es','Buenos días','Доброе утро','[1,1,0,0,0]','{"kind":"phrase"}'),('es','Muchas gracias','Большое спасибо','[1,1,0,0,0]','{"kind":"phrase"}'),
('de','Guten Morgen','Доброе утро','[1,1,0,0,0]','{"kind":"phrase"}'),('de','Vielen Dank','Большое спасибо','[1,1,0,0,0]','{"kind":"phrase"}')
ON CONFLICT(language,lemma,translation) DO NOTHING;
COMMIT;

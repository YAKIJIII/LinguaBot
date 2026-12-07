-- Small demonstration vocabulary, not a complete CEFR dictionary.
BEGIN;
INSERT INTO words(language,lemma,translation,level_mask) VALUES
('en','hello','привет','[1,0,0,0,0]'),('en','shop','магазин','[1,1,0,0,0]'),('en','travel','путешествовать','[0,1,1,0,0]'),('en','explain','объяснять','[0,1,1,0,0]'),('en','however','однако','[0,0,1,1,0]'),('en','nevertheless','тем не менее','[0,0,0,1,1]'),
('es','hola','привет','[1,0,0,0,0]'),('es','tienda','магазин','[1,1,0,0,0]'),('es','viajar','путешествовать','[0,1,1,0,0]'),('es','explicar','объяснять','[0,1,1,0,0]'),('es','aunque','хотя','[0,0,1,1,0]'),('es','no obstante','тем не менее','[0,0,0,1,1]'),
('de','hallo','привет','[1,0,0,0,0]'),('de','Geschäft','магазин','[1,1,0,0,0]'),('de','reisen','путешествовать','[0,1,1,0,0]'),('de','erklären','объяснять','[0,1,1,0,0]'),('de','obwohl','хотя','[0,0,1,1,0]'),('de','nichtsdestotrotz','тем не менее','[0,0,0,1,1]')
ON CONFLICT(language,lemma,translation) DO NOTHING;
COMMIT;

from functools import lru_cache
import spacy

MODELS = {'en': 'en_core_web_sm', 'es': 'es_core_news_sm', 'de': 'de_core_news_sm'}
LEVELS = ('A1', 'A2', 'B1', 'B2', 'C1')

@lru_cache(maxsize=3)
def pipeline(language):
    try:
        return spacy.load(MODELS[language], disable=['ner'])
    except OSError:
        nlp = spacy.blank(language)
        nlp.add_pipe('sentencizer')
        return nlp

def assess(language, samples):
    nlp = pipeline(language)
    docs = list(nlp.pipe(samples))
    words = [t for d in docs for t in d if t.is_alpha]
    sentences = [[t for t in s if t.is_alpha] for d in docs for s in d.sents]
    sentences = [s for s in sentences if s]
    n = len(words)
    mean = n / max(1, len(sentences))
    diversity = len({(t.lemma_ or t.text).casefold() for t in words}) / max(1, n)
    parsed = 'parser' in nlp.pipe_names
    subordinate = sum(t.dep_ in {'advcl', 'ccomp', 'xcomp', 'acl', 'relcl', 'acl:relcl', 'rc', 'oc', 'cp'} for t in words)
    # Illustrative thresholds, not a validated CEFR classifier. Never claim C1 from length alone.
    score = 0
    if n >= 9 and mean >= 4 and diversity >= .45: score = 1
    if parsed and n >= 24 and mean >= 7 and diversity >= .50 and subordinate >= 1: score = 2
    if parsed and n >= 40 and mean >= 10 and diversity >= .55 and subordinate >= 2: score = 3
    # C1 is reserved until calibrated assessment is available.
    return {'level': LEVELS[score], 'provisional': True, 'features': {
        'tokens': n, 'sentences': len(sentences), 'mean_length': round(mean, 3),
        'lexical_diversity': round(diversity, 3), 'subordinate_dependencies': subordinate,
        'trained_pipeline': parsed, 'method': 'heuristic_v1'}}

from functools import lru_cache
import spacy

MODELS = {'en': 'en_core_web_sm', 'es': 'es_core_news_sm', 'de': 'de_core_news_sm'}
LEVELS = ('A1', 'A2', 'B1', 'B2', 'C1')
SUBORDINATE = {'advcl', 'ccomp', 'xcomp', 'acl', 'relcl', 'acl:relcl', 'rc', 'oc', 'cp'}
# Discourse markers are evidence of complexity, not proof of grammatical correctness.
MARKERS = {
    'en': ('notwithstanding', 'nevertheless', 'nonetheless', 'whereas', 'albeit',
           'provided that', 'insofar as', 'consequently', 'furthermore', 'allegedly',
           'to the extent that', 'by contrast', 'arguably', 'hence', 'even though',
           'on the other hand', 'regardless of', 'in light of', 'in contrast to'),
    'es': ('no obstante', 'sin embargo', 'a pesar de que', 'siempre que', 'con tal de que',
           'en la medida en que', 'por consiguiente', 'por ende', 'asimismo',
           'en cambio', 'si bien', 'de ahí que', 'aun cuando', 'habida cuenta de',
           'en virtud de', 'por el contrario', 'independientemente de'),
    'de': ('nichtsdestotrotz', 'dennoch', 'gleichwohl', 'wenngleich', 'obgleich',
           'sofern', 'insofern', 'folglich', 'demzufolge', 'demnach', 'hingegen',
           'wohingegen', 'darüber hinaus', 'unter der voraussetzung', 'angesichts',
           'ungeachtet', 'zumal', 'währenddessen', 'demgegenüber'),
}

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
    parsed = 'parser' in nlp.pipe_names and all(d.has_annotation('DEP') for d in docs if len(d))
    subordinate = sum(t.dep_ in SUBORDINATE for t in words)
    # C1 needs independent evidence from multiple, non-identical samples.
    unique_samples = {}
    for doc in docs:
        tokens = [t for t in doc if t.is_alpha]
        key = tuple(t.text.casefold() for t in tokens)
        if len(key) >= 12:
            unique_samples.setdefault(key, tokens)
    complex_samples = 0
    marker_samples = 0
    distinct_markers = set()
    for key, tokens in unique_samples.items():
        if any(t.dep_ in SUBORDINATE for t in tokens):
            complex_samples += 1
        normalized = ' ' + ' '.join(key) + ' '
        found = {m for m in MARKERS[language] if ' ' + m + ' ' in normalized}
        if found:
            marker_samples += 1
            distinct_markers.update(found)
    content_lemmas = {(t.lemma_ or t.text).casefold() for t in words
                      if t.pos_ in {'NOUN', 'VERB', 'ADJ', 'ADV'}}
    # Illustrative thresholds, not a validated CEFR classifier or grammar checker.
    score = 0
    if n >= 9 and mean >= 4 and diversity >= .45: score = 1
    if parsed and n >= 24 and mean >= 7 and diversity >= .50 and subordinate >= 1: score = 2
    if parsed and n >= 40 and mean >= 10 and diversity >= .55 and subordinate >= 2: score = 3
    if (score == 3 and n >= 60 and mean >= 12 and len(unique_samples) >= 3
            and subordinate >= 4 and complex_samples >= 2 and marker_samples >= 2
            and len(distinct_markers) >= 2 and len(content_lemmas) >= 24):
        score = 4
    return {'level': LEVELS[score], 'provisional': True, 'features': {
        'tokens': n, 'sentences': len(sentences), 'mean_length': round(mean, 3),
        'lexical_diversity': round(diversity, 3), 'subordinate_dependencies': subordinate,
        'trained_pipeline': parsed, 'distinct_long_samples': len(unique_samples),
        'complex_samples': complex_samples, 'advanced_marker_samples': marker_samples,
        'advanced_markers': sorted(distinct_markers), 'distinct_content_lemmas': len(content_lemmas),
        'method': 'heuristic_v2'}}

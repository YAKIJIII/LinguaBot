"""Exercise C1 rules independently of model downloads; real models tested when installed."""
import pytest
import spacy
from spacy.tokens import Doc
from agents import trainer

from check_c1 import SAMPLES

class AnnotatedFixture:
    """Controlled token/dependency fixture: tests the rules, not parser accuracy."""
    pipe_names = ['parser']
    def __init__(self, language, with_subordinate=True, with_pos=True):
        self.blank = spacy.blank(language)
        self.with_subordinate = with_subordinate
        self.with_pos = with_pos
    def pipe(self, samples):
        for sample in samples:
            tokens = [t.text for t in self.blank.make_doc(sample) if t.is_alpha]
            # Synthetic tree with a root and two subordinate dependencies in each sample.
            deps = ['ROOT'] + ['dep'] * (len(tokens)-1)
            if self.with_subordinate and len(tokens) >= 12:
                deps[5] = 'advcl'
                deps[11] = 'ccomp'
            yield Doc(self.blank.vocab, words=tokens, heads=[0]*len(tokens), deps=deps,
                      pos=['NOUN' if self.with_pos else 'X']*len(tokens),
                      lemmas=[t.casefold() for t in tokens])

@pytest.mark.parametrize('language', ['en', 'es', 'de'])
def test_c1_rule_all_languages(monkeypatch, language):
    monkeypatch.setattr(trainer, 'pipeline', lambda lang: AnnotatedFixture(lang))
    result = trainer.assess(language, SAMPLES[language])
    assert result['level'] == 'C1', result
    assert result['provisional'] is True
    assert result['features']['method'] == 'heuristic_v2'
    assert result['features']['distinct_long_samples'] == 3

@pytest.mark.parametrize('language', ['en', 'es', 'de'])
def test_repeated_text_not_c1(monkeypatch, language):
    monkeypatch.setattr(trainer, 'pipeline', lambda lang: AnnotatedFixture(lang))
    assert trainer.assess(language, [SAMPLES[language][0]]*3)['level'] != 'C1'

@pytest.mark.parametrize('language', ['en', 'es', 'de'])
def test_untrained_fallback_not_c1(monkeypatch, language):
    blank = spacy.blank(language)
    blank.add_pipe('sentencizer')
    monkeypatch.setattr(trainer, 'pipeline', lambda lang: blank)
    result = trainer.assess(language, SAMPLES[language])
    assert result['level'] in ('A1', 'A2')
    assert result['features']['trained_pipeline'] is False

@pytest.mark.parametrize('language', ['en', 'es', 'de'])
def test_c1_requires_syntax_and_content(monkeypatch, language):
    monkeypatch.setattr(trainer, 'pipeline', lambda lang: AnnotatedFixture(lang, with_subordinate=False))
    assert trainer.assess(language, SAMPLES[language])['level'] in ('A1','A2')
    monkeypatch.setattr(trainer, 'pipeline', lambda lang: AnnotatedFixture(lang, with_pos=False))
    assert trainer.assess(language, SAMPLES[language])['level'] != 'C1'

@pytest.mark.parametrize('language', ['en', 'es', 'de'])
def test_real_spacy_c1_when_model_installed(language):
    if not spacy.util.is_package(trainer.MODELS[language]):
        pytest.skip('trained spaCy model not installed')
    result = trainer.assess(language, SAMPLES[language])
    assert result['features']['trained_pipeline'] is True
    assert result['level'] == 'C1', result

from typing import Annotated, Literal
from pydantic import BaseModel, Field, StringConstraints, ConfigDict, field_validator

Language = Literal['en', 'es', 'de']
Level = Literal['A1', 'A2', 'B1', 'B2', 'C1']
Text = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=2000)]

class StrictModel(BaseModel):
    model_config = ConfigDict(extra='forbid')

class Assessment(StrictModel):
    language: Language
    samples: list[Text] = Field(min_length=3, max_length=5)

class Word(StrictModel):
    id: int = Field(gt=0)
    language: Language
    lemma: Text
    level_mask: list[Literal[0, 1]] = Field(min_length=5, max_length=5)

    @field_validator('level_mask')
    @classmethod
    def nonempty_mask(cls, value):
        if not any(value):
            raise ValueError('empty mask')
        return value

class Turn(StrictModel):
    role: Literal['user', 'assistant']
    text: Text

class Correction(StrictModel):
    category: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=100)]
    original: Text
    corrected: Text
    explanation: Text

class TutorRequest(StrictModel):
    session_id: int = Field(gt=0)
    language: Language
    level: Level
    topic: Text | None = None
    history: list[Turn] = Field(default_factory=list, max_length=10)
    text: Text
    words: list[Word] = Field(default_factory=list, max_length=200)
    common_errors: list[Correction] = Field(default_factory=list, max_length=5)

class TutorReply(StrictModel):
    reply: Text
    corrections: list[Correction] = Field(max_length=5)
    suggested_word_ids: list[int] = Field(max_length=10)

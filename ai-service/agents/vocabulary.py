import numpy as np
from agents.trainer import LEVELS

def select_words(language, level, words):
    candidates = [w for w in words if w.language == language]
    if not candidates:
        return []
    matrix = np.asarray([w.level_mask for w in candidates], dtype=np.int16)
    query = np.zeros(5, dtype=np.int16)
    query[LEVELS.index(level)] = 1
    return [w for w, hit in zip(candidates, matrix @ query > 0) if hit]

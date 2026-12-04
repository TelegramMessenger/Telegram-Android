# Telegyou: простая разметка для плагинов (совместимо с SDK exteraGram, exteraSquad, GPL-3.0).
import re


class ParsedMessage:
    def __init__(self, text, entities):
        self.text = text
        self.entities = entities


def parse_markdown(text):
    """Убирает **, __, ` и возвращает чистый текст (сущности пока не передаются)."""
    clean = re.sub(r"(\*\*|__|~~|`)", "", str(text))
    return ParsedMessage(clean, [])

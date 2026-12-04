# Word banks

Each puzzle language has its own word list in
`core/src/main/resources/gridaveli/wordbanks/<code>.txt`.

## Source and license

| Code | Language | Source | License |
|------|----------|--------|---------|
| en | English | Original list written for Gridaveli | Project license |
| es | Spanish | Original list written for Gridaveli | Project license |
| fr | French | Original list written for Gridaveli | Project license |
| pt | Portuguese | Original list written for Gridaveli | Project license |
| ru | Russian | Original list written for Gridaveli | Project license |
| de | German | Original list written for Gridaveli | Project license |
| it | Italian | Original list written for Gridaveli | Project license |
| sv | Swedish | Original list written for Gridaveli | Project license |
| pl | Polish | Original list written for Gridaveli | Project license |
| cs | Czech | Original list written for Gridaveli | Project license |
| sk | Slovak | Original list written for Gridaveli | Project license |
| uk | Ukrainian | Original list written for Gridaveli | Project license |
| nl | Dutch | Original list written for Gridaveli | Project license |
| da | Danish | Original list written for Gridaveli | Project license |
| nb | Norwegian Bokmål | Original list written for Gridaveli | Project license |
| fi | Finnish | Original list written for Gridaveli | Project license |

All 16 lists were written from scratch for this project. They are common, everyday
nouns (animals, food, nature, home, travel, objects). Nothing was copied from a
dictionary, a corpus or another word game, so there are no upstream license
obligations. The lists are covered by the repository's license. **The repository
doesn't have a LICENSE file yet. Add one before you publish.**

## Review status

- Every list was checked by machine: every entry passes `TextNormalizer`
  (one Unicode letter per cell, no spaces, hyphens, apostrophes or digits),
  there are no duplicates, and each language has enough words for every grid size.
  `WordBankAndGeneratorTest` enforces this.
- The spelling was checked against standard modern usage, but **no native speaker
  has reviewed the lists yet.** Get one per language to proofread before release.
  Known variant mixes:
  - Spanish mixes Spain and Latin American words (for example, *patata* and
    *computadora*).
  - Portuguese mixes European and Brazilian words (for example, *comboio* and
    *abacaxi*).
- Words that need an apostrophe or hyphen are left out: Ukrainian *м'ясо*,
  French *arc-en-ciel* and Portuguese *guarda-chuva*. So is the French ligature œ.
- Russian writes ё explicitly, and the game treats it as a separate letter from е.
- German ß would be shown as capital ẞ in one cell. No current word uses it.
- Dutch IJ takes two cells (I and J).

## Statistics

| Code | Words | 3–5 letters | 6–8 letters | 9+ letters | Longest | Non-ASCII letters used |
|------|------:|------------:|------------:|-----------:|--------:|------------------------|
| en | 170 | 88 | 68 | 14 | 10 | – |
| es | 173 | 56 | 92 | 25 | 11 | Á É Í Ñ Ó Ú Ü |
| fr | 165 | 61 | 83 | 21 | 12 | Â È É Ê Î Ô |
| pt | 157 | 52 | 83 | 22 | 11 | Á Â Ã Ç É Ê Ó Ú |
| ru | 163 | 80 | 73 | 10 | 11 | Cyrillic incl. Ё Й |
| de | 165 | 79 | 68 | 18 | 12 | Ä Ö Ü |
| it | 157 | 50 | 83 | 24 | 11 | À È Ù |
| sv | 159 | 90 | 60 | 9 | 10 | Ä Å Ö |
| pl | 164 | 70 | 82 | 12 | 10 | Ó Ą Ę Ł Ń Ś Ź Ż |
| cs | 160 | 90 | 64 | 6 | 10 | Á É Í Ú Ý Č Ď Ě Ň Ř Š Ť Ů Ž |
| sk | 160 | 79 | 71 | 10 | 10 | Á É Í Ó Ô Ú Ý Č Ď Ľ Ň Š Ť Ž |
| uk | 165 | 78 | 82 | 5 | 10 | Cyrillic incl. Є І Ї Ґ |
| nl | 159 | 81 | 58 | 20 | 11 | É Ï |
| da | 154 | 83 | 60 | 11 | 12 | Å Æ Ø |
| nb | 155 | 86 | 58 | 11 | 10 | Å Æ Ø |
| fi | 161 | 76 | 55 | 30 | 11 | Ä Ö |

Each grid draws a few words from these lists. A 15 × 15 grid needs 18 words of 4–12
letters, and every language has at least 3× that many. Puzzles never run out, but
the same words come back across levels. To add variety, add words to a list and run
`./gradlew :core:test`.

## Editing a list

Separate words with spaces, one or more per line. A line that starts with `#` is a
comment. Upper or lower case both work, because words are normalized when loaded.
A word the grid can't hold makes the unit tests fail and names the file and line.
Changing a list changes future puzzles only. Saved puzzles keep their own board.

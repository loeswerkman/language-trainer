# ADR: Train generic items, organised in sections

- **Status**: Accepted
- **Date**: 2026-12-02

## Context

So far the app only trains vocabulary, and the code assumes that whatever is trained is a `Word`: answers point to a
word id, answers are evaluated against a word, and statistics are per word. The next wishes go beyond words:

- **Vocabulary**: may grow to thousands or tens of thousands of words.
- **Alphabet**: the language's letters.
- **Grammar**: initially including verb endings (present tense first, other tenses later), plurals, pronouns,
  "having" (у меня есть), and being in, on or at something (в / на, на улице), with many more topics to come.
- **Sentences**: full sentences, including questions and answers.
- **Numbers**: random numbers within configurable ranges.

Building a separate pipeline (storage, evaluation, statistics, training screen) for each of these would duplicate most
of the code we have.

## Decision

### One kind of trainable item

Everything that can be trained is an **item** with a stable **item key** (`ItemKey`, `<section>:<id>`, e.g.
`vocabulary:42`). Answers are saved against the item key, with an optional **variant** for how it was asked (for a word,
the translation direction). Statistics, "learned" and, later, spaced repetition are calculated per item key, so they
work for every section in the same way. Each section supplies its items, how answers are evaluated, and its fields for
filtering and sorting (the existing `FieldSet` engine, see the
[filterable tables ADR](2026-10-29-10-00-filterable-tables.md)).

Vocabulary keys use the database word id for now. Moving to keys based on the word's content (for example the Russian
lemma) can be done later with a migration that rewrites the keys.

### Sections of a language

A language is divided into sections: **Alphabet**, **Vocabulary**, **Grammar**, **Sentences** and **Drills** (generated
exercises such as numbers, later times and dates). Content comes from YAML in the repository (vocabulary, grammar,
sentences) or is generated in code (drills).

### Grammar is trained per topic

- Every grammar topic is its own view with its own fields, default query and saved query, like the vocabulary table
  and training have today. Filters work within a topic (e.g. verbs by person). A mixed review across topics may come
  later as a separate view.
- Grammar content lives in **separate grammar files**, not in the vocabulary entries, for example the present tense
  forms of verbs or a table of pronouns per case. Items are generated from forms where a topic is a table of forms,
  and written out as exercises (fill-in-the-blank or whole sentences) where it isn't. A grammar entry refers to its
  vocabulary word by the Russian text (e.g. the infinitive `читать`). That link gives the lesson the word's
  translation for the list of required words and for lookups during training.
- Grammar answers need their own evaluation: a distance of one letter is often a different form (книга / книги), not a
  typo. An answer that matches another form of the same word is incorrect, and the feedback says which form it is.

### Required words are shown, not assumed

Grammar requires knowledge of some basic words, which might or might not have been learned already through the
vocabulary. To best handle this, grammar training uses as few different words as possible. At the start of a lesson it
lists the words that are needed, with their translations, and during training these words can be looked up. This way,
the grammar lesson does not require the words to have been learned in the vocabulary section first, but does allow the
user to check and learn required pre-knowledge.

## Why

- One item model keeps answer storage, statistics and training shared, so a new section only adds its content, its
  evaluation and its fields.
- Per-topic views fit the existing per-view queries: topics have different fields, which one shared filter couldn't
  express well.
- Separate grammar files keep the vocabulary entries small and let grammar grow on its own (more tenses, more tables)
  without touching thousands of words.
- Showing the required words keeps grammar training about grammar, also with words that haven't been trained yet.

## Consequences

- **Positive**: new sections reuse storage, statistics and (after the next refactoring step) the training screen.
  Answers keep their history through the migration that introduced item keys.
- **Negative**:
  - Because grammar entries refer to vocabulary words by their Russian text, changing that text in the vocabulary
    breaks the link, and the lesson loses the word's translation. Validation at startup reports grammar entries whose
    word isn't found in the vocabulary.
  - Vocabulary keys still depend on database ids, which depend on word + category, so renaming a word still starts
    its history again.

## Implementation steps

1. Database migrations and answers by item key (done, see the
   [SQLite ADR](2026-10-28-13-15-sqlite.md#update-migrations-with-flyway-2026-12-02)).
2. A generic training core, with vocabulary as its first section (done: `Card`, `TrainingSection` on the server,
   `TrainingDefinition` in the app).
3. A grammar section with a list of topics.
4. Present tense verbs, end to end, including the grammar evaluation.
5. An overview table per topic.
6. Plurals, 7. pronouns, 8. written exercises with "having", 9. в / на.
10. Later: numbers, alphabet, sentences, spaced repetition, splitting and importing vocabulary, mixed review.

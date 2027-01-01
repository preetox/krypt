# Ranking

KRYPT Search starts with Tantivy's BM25 scoring over separate typed fields:

- `title` — boost `4.0`
- `headings` — boost `2.5`
- `description` — boost `2.0`
- `content` — boost `1.0`

No ads, no paid placement, and no hidden user-profiling boosts.

## Planned evaluation

Once the initial corpus is large enough to measure meaningfully, we will track:
- Precision@K
- NDCG
- Mean Reciprocal Rank (MRR)
- Duplicate-result rate

No ranking metrics are claimed until an evaluation dataset is checked in and measured.

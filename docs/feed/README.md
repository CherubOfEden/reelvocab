# ReelVocab Daily Feed

ReelVocab's Home screen shows a "Word of the Day" from the local dictionary and a Cinema Card — a film-history fact on even study days, or a movie recommendation on odd study days. This repository's `docs/feed` folder is the starter location for a self-hosted daily feed file that the app can fetch when the user is online.

## Schema

Compact example (from `feed_default.json` — truncated to 1 fact + 1 recommendation):

```json
{
  "version": 1,
  "generatedAt": "2026-12-16T00:00:00Z",
  "facts": [
    { "id": "roundhay-garden-1888", "text": "Roundhay Garden Scene, filmed by Louis Le Prince in 1888, is often cited as the earliest surviving motion picture.", "category": "history", "reviewed": false }
  ],
  "recommendations": [
    { "id": "the-godfather-1972", "title": "The Godfather", "year": 1972, "hook": "Rich dialogue and deliberate pacing make this crime drama a strong source of everyday and formal English.", "listening": "medium", "genre": "crime", "reviewed": false }
  ]
}
```

Full model: see `core/data/src/main/kotlin/app/reelvocab/core/data/feed/FeedModels.kt`.

Parser + sanitizer: `FeedParser.kt` (strips HTML, truncates to 220/120/80 char limits, drops invalid items, rejects `version > 1`).

Allowed values:

- `fact.category`: `history` | `technique` | `awards` | `technology`
- `recommendation.listening`: `easy` | `medium` | `hard`
- `recommendation.genre`: `drama` | `comedy` | `thriller` | `sci-fi` | `documentary` | `animation` | `romance` | `action` | `horror` | `war` | `crime` | `fantasy` | `historical`

## Hosting options (pick one)

1. **GitHub raw URL** — commit `docs/feed/feed.json` to a public repo, use the raw URL.
2. **Cloudflare Pages** — deploy `docs/feed/` as a static site, use the public URL.
3. **Cloudflare Worker route** — serve `feed.json` from the existing Worker (already handles AI enrichment).

## Enabling the online feed

1. Replace the empty `FEED_URL` `buildConfigField` in `app/build.gradle.kts` with your hosted `https://` URL.
2. Rebuild the app.
3. The app will fetch the feed once a day when online (H4).

## Security

- The feed URL is public. Never include secrets or personal data.
- Only `https://` URLs are allowed by the parser.
- The parser validates the manifest version and drops invalid items.
- Every item in the feed has `reviewed=false` until an owner-marked review pass.

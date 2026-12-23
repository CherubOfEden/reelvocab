THE F-SERIES
F1 Build label uses github.event.pull_request.head.sha for pull_request runs, github.sha for push runs.
F2 Debug tools next to their feature (Reminder diagnostics at the bottom of the Reminders screen, debug only; Add sample notification in the notification center overflow, debug only; Reset guide state on the Guide page, debug only; remaining debug rows under "Developer (debug)" in Settings).
F3 Test notifications never touch adaptive state.
F4 Notification small icon ic_stat_reelvocab (clapperboard vector, single colour, 24dp wrapper); no pause icon except a paused recording.
F5 Saved card: meaning and example come from the same sense row (test with "stern").
F6 Reminders screen: remove nothing; group controls under headings with a one-line explanation; visible Restore button on the slowed-down message; test buttons debug only; full-screen switch stays ON by default.
F7 Unlocked full-screen layer (Snooze 10 min, Review now, Dismiss, visible scrim, blocks taps behind, Dismiss always works) and a heads-up notification when locked; owner decision B: no lock-screen takeover, no USE_FULL_SCREEN_INTENT.
F8 Synonyms: the dictionary stores relations per word, not per sense. Show a "Same as" line (in the overlay card, the notification, the deck card and the definition panel) only when the word has exactly one sense or the relation is sense-specific; otherwise hide it. Apply an offensive-term filter everywhere synonyms appear. Tests: "stern" shows no synonyms; a one-sense word still shows them; a blocked term is removed.
F9 Report first, no code: where the Dictionary tab's Word of the Day is chosen. If it can reuse Home's acceptableWotd and pickSense (one shared function), change it to use them so both show the same word; if not, report why.

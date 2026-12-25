# Security

## Reporting a vulnerability

Report it privately at
<https://github.com/TheScottBot/JFN/security/advisories/new>, or with "Report a
vulnerability" on the repository's Security tab. Please do not open a public
issue for it.

Only the [latest release](https://github.com/TheScottBot/JFN/releases/latest)
gets fixes.

## What JFN trusts

- Any app on the phone can send JFN text or a `geo:` link, so everything it
  receives is treated as untrusted.
- It follows links only over HTTPS and only on Google's own hosts.
- It opens only the Wahoo app, and Wahoo asks before anything goes to the ELEMNT.
- Internet is its only permission. It stores nothing and does not log coordinates.

# Stochastik Live

Interactive classroom tool for teaching probability and statistics in real time. A teacher opens a session, shares a short room code (or direct link in Moodle), and students submit experiment trials from their devices—no accounts needed.

The classroom screen aggregates all trials live so students can watch empirical frequencies converge toward theoretical probabilities.

## Planned Experiments (`v1.0.0`)

1. **Coin Flip & Law of Large Numbers (LLN):** Empirical vs. theoretical probability, live 95% confidence interval, and an optional biased-coin mode for hypothesis testing in class.
2. **Monty Hall Problem:** Live comparison between *stay* and *switch* strategies.
3. **Birthday Paradox:** Anonymous month/day (`MM-DD`) submissions with live collision detection.
4. **Configurable Urn / Dice:** Discrete distributions (e.g., sum of $k$ dice or draws with/without replacement) for general coursework.

## Architecture & Docs

- [Class Diagram](docs/architecture/class-diagram.md)
- [Live Trial Sequence Diagram](docs/architecture/sequence-diagram.md)
- [ADR-001: Ephemeral in-memory sessions](docs/architecture/ADR-001-ephemeral-sessions-and-privacy.md)
- [ADR-002: Per-session locking & injectable Clock](docs/architecture/ADR-002-session-concurrency.md)
- [ADR-003: Domain decoupling](docs/architecture/ADR-003-domain-decoupling.md)
- [Changelog](CHANGELOG.md)

## Status

Currently in **v0.1.0** development (core statistical domain, ephemeral sessions, and concurrency tests).

## License

MIT — see [LICENSE](LICENSE).
# Contributing

Use JDK 25, Maven 3.9 and Node 24. Run mvn -f backend/pom.xml verify, then npm ci and npm run build in frontend. Follow [the test guide](docs/testing.md) for Playwright. Format Java with google-java-format and TypeScript with Prettier. Use synthetic fixtures only.

Include a failing regression test for behavior changes. Add forward Flyway migrations instead of rewriting applied versions. Explain authorization scope, transaction boundaries, schema compatibility and how to roll back. Never commit generated passwords, imported realm data directories, browser storage or logs.

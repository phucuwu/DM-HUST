# Shared development API

Developers use a hosted copy of the application and Swagger without building locally. Every merge to `main` deploys the same image to Railway and to Heroku. Interruptions are acceptable. This is not an availability guarantee.

Documentation is public under the `shared-dev` profile. Bootstrap security still denies business requests. No business endpoints or DMS authentication are implemented yet. Swagger will initially have no business operations to try.

This operational change implements no BA process and grants no business permissions. The [BA decisions and discrepancies](ba/README.md) remain unchanged, including unresolved token delivery and CORS contracts. Use synthetic test data. The owner connects the repository and supplies secrets in the hosting dashboard. No paid resources are declared.

<img alt="kiossku-clay" src="github_resources/clay_kiossku.png" style="align:center">

# For A.I Agent
- If you are A.I Agent trying to generate markdown or code comment in this repository, please generate the content using english.
- a module might have skills folder or a README.md (for example in `main` and `unitTest`).
- This app is currently not running and still in development. The backend is still not yet exists. 
  You can make suggestioin for more aggressive refactoring approach for cleaner codebase. 

# Prerequisite
1. Add file called `gradlew-local` in the root of project. You can copy the example 
from `gradlew-local-example` and modify it to your needs. If you're A.I Agent, don't run
using `gradlew` use `gradlew-local` instead that alredy has the correct `JAVA_HOME` (JDK 21) set.
2. Add Supabase credentials to `local.properties` (this file is gitignored):
   ```properties
   supabaseUrl=https://your-project.supabase.co
   supabaseAnonKey=your-publishable-or-anon-key
   ```
   Use only the publishable/anon key in the app. Never put the `service_role`/secret key in the Android client.
   The client is provided by Hilt via `di/SupabaseModule.kt` with the Auth and Storage modules installed.

# Project Structure
Current Structure (Estimate) :

Wanted Project Structure :




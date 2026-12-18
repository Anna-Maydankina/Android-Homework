# Room schema history

Room schema export is enabled in `app/build.gradle.kts` and writes the current schema to this directory during KSP compilation.

The migration history is kept in `VirtualCatDatabase.kt`:
- 1 to 2: add the `note` field to `cats`;
- 2 to 3: add `cat_facts` and `cat_care_events`;
- 3 to 4: normalize the cache and care-event tables while copying their existing rows.

After a successful Gradle build, commit the generated `4.json` schema file here. Keep earlier exported schema JSON files in this directory when they have been generated; do not replace them with a newer version.

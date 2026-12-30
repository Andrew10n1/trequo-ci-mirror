# Test resources: mirrors of src/main/assets

`canonical_library.json`, `transfer_bank.json` and `decision_scenarios.json`
are byte-identical copies of the shipped files in
`android/app/src/main/assets/`.

The bundled-file tests (`CanonicalLibraryTest`,
`TransferProtocolTest`, `DecisionEngineFirstAttemptTest`) load them via
`getClass().getResourceAsStream("/...")`, which reads the test classpath
(`src/test/resources`) — NOT `src/main/assets`, which Gradle does not put
on the unit-test classpath. CI run #364 (PR #22) failed on exactly this:
all 4 failures were the `assertNotNull` lines, because the files were
missing here. The local harness had masked it by copying the assets onto
its own classpath.

If you change a shipped asset, update its copy here in the same commit,
or the tests will keep passing against stale data.

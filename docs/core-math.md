# Phase 0A core execution

Pure Java 17. Each stage gets tests first, independent review, and
`./gradlew :core:test :fabric:build` before focused commits of up to seven files.

| Stage | Decision and verification |
| --- | --- |
| Math | T01–03 and invalid inputs passed. At 30 million blocks the cardinal case uses 1e-9, additional arbitrary rotations allow half a world-coordinate ULP plus arithmetic rounding. |
| Kinematics | T04–06 passed. Release and boarding share the end-pose surface velocity. Reviewed spin sign, zero motion and uniform scaling. |
| Collision | T07–10 passed. Confirmed Y-first ties, final-pass residuals and asymmetric bitmap bounds. Inflate Y by the base margin and cap the sagitta angle at one revolution for longer sweeps. |

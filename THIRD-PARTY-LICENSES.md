# Third-party licenses

GatesPlus itself is licensed under LGPL-3.0-only (see `LICENSE` and `COPYING`). The GatesPlus jar also contains the unmodified libraries below, each under its own license. The license texts are in the `licenses` folder (inside the jar: `META-INF/licenses`).

| Library | Version | License | Text | Source code |
|---|---|---|---|---|
| MySQL Connector/J | 26.10.0 | GPL-2.0 with the Universal FOSS Exception 1.0 | `mysql-connector-j-LICENSE.txt` | [sources jar](https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/26.10.0/mysql-connector-j-26.10.0-sources.jar), [GitHub](https://github.com/mysql/mysql-connector-j) |
| SQLite JDBC | 3.54.1.0 | Apache-2.0, parts BSD-2-Clause | `Apache-2.0.txt`, `sqlite-jdbc-LICENSE.zentus.txt`, `sqlite-jdbc-NOTICE.txt` | [GitHub](https://github.com/xerial/sqlite-jdbc) |
| HikariCP | 7.1.0 | Apache-2.0 | `Apache-2.0.txt` | [GitHub](https://github.com/brettwooldridge/HikariCP) |
| SnakeYAML | 2.7 | Apache-2.0 | `Apache-2.0.txt` | [Bitbucket](https://bitbucket.org/snakeyaml/snakeyaml) |
| fabric-permissions-api | 0.7.0 | MIT | `fabric-permissions-api-MIT.txt` | [GitHub](https://github.com/lucko/fabric-permissions-api) |

MySQL Connector/J is used together with GatesPlus under the Universal FOSS Exception: GatesPlus is distributed with its complete source code under an OSI-approved license. The connector itself remains under GPL-2.0 with that exception.

When you update a library in `gradle.properties`, update the version, the links and the license texts here as well.

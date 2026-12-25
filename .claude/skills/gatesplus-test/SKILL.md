---
name: gatesplus-test
description: Testen van de GatesPlus-mod - unit-tests, server-gametests in een echte wereld, e2e-tests met de echte Minecraft-client (met screenshots) en code coverage. Gebruik deze skill alleen als de gebruiker vraagt om te testen, om iets "in het spel" te controleren, of om tests/coverage toe te voegen.
---

# GatesPlus testen

Claude test zelf in het spel (gevraagd door de gebruiker). Antwoord in het Nederlands.

## 1. Draaien

Draai de volledige suite alleen als de gebruiker het vraagt. Na een gewone wijziging volstaan de betrokken unit-tests: `./gradlew test --tests '*ConfigLoaderTest'`.

```bash
T=.claude/skills/gatesplus-test/scripts
$T/run-tests.sh                 # alles naast elkaar + coverage (ongeveer een minuut)
$T/run-tests.sh unit server     # zonder client (geen venster)
$T/coverage.py                  # coverage per klasse, slechtste eerst
$T/coverage.py GateService SessionManager   # ook de niet-geteste regelnummers
```

| Reeks | Gradle-taak | Waar | Waarvoor |
|---|---|---|---|
| unit | `test` | `src/test` | pure logica: config, opslag, tellers, taalbestanden |
| server | `runGameTest` (ook deel van `build`) | `src/gametest` | alle spelregels: `GateService`, `SessionManager`, bescherming, commando's |
| client | `runClientGameTest` | `src/gametest/.../client` | echte client: muisklikken, wat de speler ziet, animatie, wereld herladen |

- De client opent een Minecraft-venster en heeft dus een beeldscherm nodig. Zeg het de gebruiker vooraf.
- **Bekijk de screenshots** met Read: `build/run/clientGameTest/screenshots/`. Een geslaagde test zegt niets over hoe het eruitziet.
- Geen EULA nodig: de gametest-server is geen gewone dedicated server en de client speelt singleplayer. Laat `eula = false` in `build.gradle` staan en gebruik nooit `worldBuilder().createServer()`.
- De testwerelden staan los van `run/`; de werelden en poorten van de gebruiker worden niet geraakt.
- Mislukt er iets: `build/run-tests.log`, `build/run/gameTest/logs/latest.log`, `build/run/clientGameTest/logs/latest.log`.

## 2. Een servertest schrijven

`GateScenario` geeft per test een gebied van 8×8×8 met een standaardpoort (3×3, `C1`–`C2`, trigger op `TRIGGER`, stroom met `power(true)`). `TestPlayer` is een speler zonder client-mod: zijn klikken en commando's lopen door dezelfde spelcode als die van een echte speler.

```java
@GameTest(maxTicks = 60)
public void powerOpens(GameTestHelper helper) {
	GateScenario t = new GateScenario(helper);
	TestPlayer p = t.survival();
	Gate g = t.buildPlain(p);                       // 9 aarde betaald, geen animatie
	t.power(true);
	helper.startSequence().thenExecuteAfter(CHECK, () -> {
		t.state(g, GateStatus.OK, true, 0);     // status, open, blokken in de wereld
		t.succeed();                            // ruimt ook spelers en poorten op
	});
}
```

Valkuilen:
- Alle tests delen één server en lopen door elkaar. Andere config alleen via `GateScenario.withConfig(yaml, () -> ...)`, binnen één tick; nooit `loadAll`, `shutdown` of `cancelAll` aanroepen.
- Posities zijn relatief; gebruik `t.abs(...)` voor alles van de mod.
- De bijl zit niet vanzelf in de hand als het eerste vak vol is: `p.hold(Wand::isWand)`.
- Controleer meldingen op sleutel: `t.got(p, "gate.blocked", g.name())`.
- Op een klik antwoordt het spel met het echte blok; nepblokken volgen een tick later.
- Vernielt de test blokken in de buurt, zet dan eerst een sterke trigger (obsidiaan).
- Een nieuwe testklasse moet in `src/gametest/resources/fabric.mod.json`.

## 3. Regels

- Nieuw gedrag of een opgeloste bug krijgt een test die zonder de wijziging faalt.
- Faalt een test, zoek dan eerst uit of de mod of de test fout is. Pas nooit de verwachting aan om hem groen te krijgen; bij twijfel over het gewenste gedrag: vraag het de gebruiker.
- Houd `GateService` en `SessionManager` boven 95% regels gedekt.

## 4. Wat de gebruiker zelf moet bekijken

Of de animatie vloeiend aanvoelt, meerdere echte spelers tegelijk, een echte client zonder de mod, LuckPerms, claim-mods en MySQL. Zeg dat er eerlijk bij.

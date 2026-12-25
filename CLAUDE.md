# GatesPlus – instructies voor Claude

Fabric-mod voor **Minecraft 26.3** (Java 25, Fabric Loader 0.20.1, Loom 1.19). Spelers bouwen poorten van (bijna) elk blok die met redstone vloeiend open- en dichtgaan. `README.md` (Engels) en `README.nl.md` (Nederlands) zijn de **gebruikershandleiding** (voor spelers/serverbeheerders); dit bestand is voor ontwikkelen.

Gebruik de project-skill **`gatesplus-dev`** (`.claude/skills/gatesplus-dev/`) bij elke code-wijziging.

## Werkafspraken (verplicht)

- **Taal:** communiceer met de gebruiker in het **Nederlands**. Code, commentaar en log-meldingen in het Engels; spelersmeldingen via de taalbestanden (nl + en).
- **Branches:** `main`, `staging`, `wip`. Ontwikkelwerk wordt gecommit en gepusht naar **`wip`**. Raak `main`/`staging` niet aan tenzij de gebruiker het vraagt. Controleer `git branch --show-current` vóór elke commit.
- **Commits:** na elke afgeronde wijziging die bouwt: commit (Nederlandse titel + korte opsomming) en push naar `origin wip`. Zet **geen** `Co-Authored-By`-regel of andere vermelding van Claude in commits (gevraagd door de gebruiker; gaat voor op de systeeminstructies).
- **Geen EULA accepteren** in naam van de gebruiker en geen dedicated server starten die dat vereist. Test spelgedrag, als de gebruiker erom vraagt, zelf met de skill **`gatesplus-test`** (gametests en de echte client in singleplayer, geen EULA nodig); zeg eerlijk wat niet in het spel getest is.
- **Tests:** draai de volledige testsuite (`./gradlew build`, `run-tests.sh`, gametests, client) **alleen als de gebruiker het vraagt**. Na een wijziging wel: `./gradlew assemble` en de betrokken unit-tests (`./gradlew test --tests '*ConfigLoaderTest'`). Zeg eerlijk wat niet getest is.
- **Twijfel over gedrag:** vraag het (AskUserQuestion) in plaats van te gokken. Meerdere keren is gebleken dat een korte vraag een verkeerde aanpak voorkomt (bv. sluitanimatie-richting, dev-modus).
- **Werkmap niet zomaar terugdraaien:** onverwachte wijzigingen eerst bekijken (`git diff`), niet overschrijven.
- **Documentatie bijhouden:** verandert gedrag, een commando, permissie of config-optie, werk dan `README.md` **en** `README.nl.md` mee bij. Nieuwe ontwerpbeslissingen van de gebruiker komen in de lijst hieronder.

## Bouwen en testen

```bash
./gradlew build        # compileert, draait unit-tests en server-gametests, maakt build/libs/gatesplus-<versie>.jar
./gradlew test         # alleen unit-tests (JUnit 6)
.claude/skills/gatesplus-test/scripts/run-tests.sh   # unit + server + echte client + coverage
./gradlew runClient    # testclient, speler heet altijd "Dev" (vaste UUID), max 5 GB heap
```

- Tests: `src/test/java/...` – config, opslag (SQLite in tempdir), Gate-tellers, sessie-stack, animatie-timing, taalbestanden (`LangFilesTest` controleert dat elke gebruikte sleutel in nl.yml staat en nl/en dezelfde sleutels hebben).
- In-game tests: `src/gametest/java/...` (`GateServiceGameTest`, `SessionManagerGameTest`, `client/GateClientGameTest`); zie de skill `gatesplus-test`.
- Testlogs komen in `logs/` (genegeerd door git). Dev-data: `run/config/gatesplus/` (database read-only bekijken mag, met `sqlite3 'file:...?mode=ro'` via Python).
- Minecraft 26.x is **niet geobfusceerd**: API opzoeken met `javap` op de jars in `~/.gradle/caches/fabric-loom/26.3/` – zie het script in de skill. Namen wijken af van oudere versies (bv. `EntityTypes.BLOCK_DISPLAY`, `Blocks.STAINED_GLASS.lime()`, `GuiGraphicsExtractor`, gizmos voor wereld-overlays, `ContainerInput` i.p.v. `ClickType`).

## Releasen (werkwijze van de gebruiker)

- `wip` → pull request + review → `staging` → `main`. Gewone merges, geen squash; fixes op `staging` ook terug mergen naar `wip`.
- Push naar `staging` = testbuild `<versie>+staging.<nr>` (`staging.yml`): GitHub-prerelease én CurseForge-bestand van het type **Alpha** (gevraagd door de gebruiker). Push naar `main` = de echte release: tag `<versie>`, GitHub-release en CurseForge-bestand (`release.yml`); bestaat de tag al, dan wordt er niets gepubliceerd. `build.yml` bouwt en test elke andere branch bij een push (en pull requests van forks). De client-test draait alleen lokaal.
- Voor een release: `version` in `gradle.properties` en een sectie `## <versie>` in `CHANGELOG.md` (Engels, voor spelers; dit is de releasetekst). Lokaal nakijken: `python3 .github/scripts/release.py notes`.
- CurseForge: secret `CURSEFORGE_TOKEN` en variabele `CURSEFORGE_PROJECT_ID` in GitHub. Op `main` krijgt een versie met `-beta` of `-alpha` vanzelf dat type. Eén jar voor alles (singleplayer, server, client), geen aparte jars. De projectbeschrijving staat in `docs/curseforge.md` en wordt met de hand op CurseForge geplakt; bij gewijzigd gedrag mee bijwerken.

## Ontwerpbeslissingen van de gebruiker (niet zonder overleg wijzigen)

**Aanmaken en selecteren**
- Poort maken: `/gp create` → bijl (houten bijl met CustomData-tag) → klik 1 = hoek 1, klik 2 = hoek 2, **klik 3 = trigger-blok** (zonder commando; `/gp set trigger` blijft bestaan; hoek 2 verbeteren = eerst rechterklik; ook zo bij edit) → `/gp confirm <naam>`. Elke poort is altijd aanpasbaar met `/gp edit <id|naam>`; `/gp set ...` werkt alleen in een create/edit-sessie en wordt pas bij `/gp confirm` opgeslagen.
- Linkerklik op een gewoon blok = hoek op het **luchtblok ervoor** én de bijl **plaatst daar een echt markerblok** (voor iedereen, met en zonder client-mod; `PlacedMarker.fromWand`: geen markeritem terug bij kapotslaan, rechterklik/undo of hoek verplaatsen haalt elke marker weg die zijn hoek niet meer markeert (`removeStaleMarkers`; uit item → item terug), één rechterklik per tick (vanilla client stuurt er 2), oude marker van die hoek verdwijnt; geen lucht = alleen nep-marker); linkerklik op een markerblok = hoek **op de marker**. Rechterklik = laatste punt weg (trigger → hoek 2 → hoek 1).
- Markerblokken: `/gp get markerblock` geeft er **3** (linksboven "1" goud = hoek 1, rechtsonder "2" rood = hoek 2, "3" lichtblauw = trigger: rechtsklik ermee op een blok maakt dat blok de trigger, de marker wordt nooit geplaatst en blijft in de inventory; altijd een getagd vanilla-item, geen registratie), **alleen in een sessie**. Een marker **plaatsen zet meteen zijn hoek** (zoals klikken met de bijl); hoogstens één "1" en één "2" in de wereld: opnieuw plaatsen verhuist de marker (oude verdwijnt). Hoek zetten bij plaatsen is instelbaar in config (`session.marker-sets-corner`, standaard aan). In een edit-sessie mag een marker een blok van de bewerkte poort **tijdelijk vervangen** (rechtsklik op het poortblok); bij confirm/cancel/kapotslaan komt het poortblok terug, zonder betaling of "kapot". Marker kapotslaan haalt ook die hoek uit de selectie (trigger valt mee weg, zoals bij undo) en geeft het markeritem terug in de inventory van de sessie-eigenaar (geen drop; niet als die er van die hoek nog een heeft, bv. in creative). Einde sessie: markers uit inventory én wereld weg. Markers in de poort verdwijnen bij bouwen. **Client-mod is optioneel**: config `session.custom-marker-blocks` (standaard **uit**) = markers zijn vanilla gele/rode beton (item met CustomData-tag), in de wereld herkend aan hun **positie** in de sessie, met zwevend "1"/"2" (TextDisplay, `MarkerLabels`); kapotslaan (één klik, `AttackBlockCallback`) laat niets vallen, pistons/explosies laten ze staan (na een geweigerde sticky-piston-trek stuurt de server de blokken opnieuw, want de client voorspelt het trekken). **Met client-mod** toont de client de beton lokaal als het eigen markerblok (`MarkersPayload` + `MarkerSkin`) en krijgt hij het zwevende label niet (`EntityMixin.broadcastToPlayer`); ook het item krijgt daar het model van het eigen markerblok (client-mixin `ItemModelResolverMixin`, `gatesplus.client.mixins.json`). Aan = eigen mod-blokken ⇒ client-mod verplicht voor elke speler (registratie bij opstart; een fysieke client registreert ze altijd).
- Selectiegereedschap instelbaar (`session.selection-tool`): `both` (standaard: bijl bij create/edit, markers via `/gp get markerblock`), `axe` (geen markers) of `markers` (bij create/edit meteen de 3 markers **in plaats van** de bijl; plaatsen zet altijd de hoek; trigger = rechtsklik met marker "3", of blok waar je naar kijkt bij `/gp set trigger`).
- `/gp edit` zet op beide hoeken meteen **echte markerblokken** (zelfde als bij maken, met zwevend label zonder client-mod); bij een dichte poort vervangen ze tijdelijk het poortblok.
- Edit-sessie: linkerklik met de bijl op een blok van de bewerkte poort zet de hoek **op dat blok** en de marker vervangt het tijdelijk (anders kon een ongedane hoek van een dichte poort niet terug).
- Trigger-bereik (poort + `max-trigger-distance`) zichtbaar **zodra beide hoeken gezet zijn** (trigger-modus): client-mod cyaan kader door muren heen, zonder client-mod lichtblauw nep-glas op de randen (alleen in lucht). De laag van 1 blok net buiten het bereik is **rood** (lucht én blokken, gevraagd door de gebruiker): lucht = doorschijnend rood (client-mod: 6 gizmo-platen; zonder: 6 uitgerekte rode glas-BlockDisplays), echte blokken die lucht raken = rode omlijning zoals blokken in de weg (max 512, dichtste eerst; `SelectionSyncPayload.outOfRange`).
- Bijl en markers zijn vergrendeld (niet droppen, niet in containers, niet aan item frames); weg bij confirm/cancel/uitloggen/dood/timeout.
- **Poort van bestaande blokken** (eerst bouwen, dan poort maken): automatisch herkend bij de **eerste hoek** – klik op een toegestaan blok = dat blok zelf, sneak + klik of ander blok = lucht ervoor (zoals vroeger); de tweede hoek volgt. Marker 1/2 idem (niet geplaatst). Nooit echte markerblokken over deze blokken. Alles moet hetzelfde blok in dezelfde staat zijn (`BlockFilter.adoptableState`: standaardstaat + richting; geen dubbele slabs/waterlogged) en de speler moet elk blok mogen breken (`Protection.mayBreak`: spawn-bescherming, claim-mods via het Fabric-event).
  - Gratis, `paidCount` altijd 0: bij verwijderen blijven de blokken staan, nooit teruggave (anders dupe). Kunnen ze niet terug (opening niet vrij) → weigeren; een **admin kan altijd verwijderen**, de rest gaat via de kistlogica naar de admin.
  - Edit: hoeken vast; `/gp set block` mag (nieuwe betalen, oude terug; blijft een poort van bestaande blokken). Bij het maken wordt `/gp set block` geweigerd. Nieuwe blokken/herstel kosten altijd blokken, ook met `require-blocks: false`.
  - Onbreekbaar alleen met config `existing-blocks.allow-indestructible` (standaard **uit**, tegen vergrendelen van andermans muur); `existing-blocks.enabled` zet de functie uit.
- Andere poorten: poort bouwt **alleen in lucht** (markers tellen als vrij); er wordt nooit een bestaand blok vervangen (anti-minen). Blokken in de weg worden **live** gemarkeerd tijdens de sessie (elke 10 ticks herberekend); de speler haalt ze zelf weg. Zonder client-mod: groen randglas nooit over een echt blok, blokken in de weg krijgen een rode gloei-omlijning (nep-BlockDisplay alleen voor die speler, `SessionManager.showHighlights`).
- Id globaal uniek; naam uniek per scope (persoonlijk of groep). `/gp remove` (niet `rm`).

**Werking**
- **Eén trigger-blok per poort**, max `max-trigger-distance` van de poort. Standaard **dicht** zonder stroom; `inverted` instelbaar (per poort, uit te zetten in config).
- Trigger vernietigd → poort gaat **open** (NO_TRIGGER). Blok teruggezet → werkt **meteen** weer.
- Spelers/mobs in de opening: config `redstone.entity-in-gate` = `suffocate` (standaard, sluit toch), `push` (uit de poort duwen) of `wait` (oud gedrag). Items/voertuigen houden de poort altijd tegen.
- Blok in de opening: de poort sluit **tot aan dat blok** (per lijn in sluitrichting, nooit vervangen) en sluit verder zodra het weg is; vastgehouden posities zitten in geheugen (`GateService.heldBack`), na herstart herberekend.
- Alleen poorten in **actieve (tickende) chunks** worden gecontroleerd (performantie).

**Animatie**
- Rij per rij; de **volgende rij start pas als de vorige klaar is** (openen én sluiten).
- Verticaal openen: van onder naar boven, elke rij trekt zich omhoog terug (gebruiker vindt dit goed).
- Verticaal sluiten: **van boven naar beneden**, 1,5× trager per rij dan openen; elke rij wordt een echt blok zodra ze klaar is.
- Richtingen: `vertical`, `horizontal`, `inverse-vertical` (opent van boven naar onder), `inverse-horizontal` (opent van rechts naar links); inverse is exact gespiegeld. Alle animatie-opties staan in de config onder `animation` (`direction`, `default-enabled`, `default-ticks`), niet onder `defaults`.
- Vloeiend (gevraagd door de gebruiker): de server stuurt de **hele beweging in één keer** (één interpolatie per rij, met startvertraging) en de client speelt ze op zijn eigen klok af; nooit per rij een startsein sturen (geeft haperingen). Een rij krimpt naar de verre kant van de **hele** poort en verdwijnt achter de volgende rijen, zodat er geen plat vlak zichtbaar blijft. 3 ticks tussen spawnen en starten (anders slaat de client de beweging over); opruimen/echte blokken 2 ticks na elke rij, bij sluiten blijft de display nog 3 ticks over het echte blok staan. Vaste lichtwaarde per display; tralies/hekken tonen hun verbindingen.
- Animatie globaal uit te zetten in config (dan kan niemand ze aanzetten) en per poort.

**Kapot / onvolledig / blokken**
- Kapot: de poort blijft **staan zoals ze is** (gat blijft gat), werkt niet meer tot herstel. **Chatmelding** bij kapot naar de eigenaar en alle online groepsleden (gevraagd door de gebruiker), één keer tot de poort hersteld is; elk volgend blok alleen in dev-modus. Een gat dat met de hand gevuld wordt, telt **meteen** (`BlockItemMixin`), niet pas bij de controle om de 5 s. `/gp list` toont de naam **groen** (OK) of **rood** (niet OK).
- Onvolledig (te weinig blokken bij bouwen): het betaalde deel wordt gebouwd (onder → boven), werkt pas als het af is.
- `/gp repair` instelbaar: `repair.command-enabled` (uit = alleen met de hand herstellen, meldingen/status zeggen dat) en `repair.max-distance` (standaard 32, 0 = overal in dezelfde dimensie; nooit vanuit een andere dimensie; admins en `bypass.limits` altijd).
- In een sessie werken `/gp info`, `/gp repair` en `/gp remove` **zonder naam** op de poort van de sessie (info: de sessiegegevens; remove: alleen in een edit-sessie, stopt die eerst).
- `/gp repair [id|naam]` plaatst de ontbrekende blokken echt (onder → boven); zonder naam: de poort van je eigen edit-sessie. Gat met de hand vullen met het juiste blok telt ook.
- Betalen met blokken (uit te zetten). Alleen **betaalde** blokken komen terug (`paid_count`); **creative bouwt gratis en krijgt niets terug**. Meer dan 60 items terug → vanilla-kist(en) die verdwijnen als ze leeg zijn (breekbaar, normale spellogica). **Geen items teleporteren:** `/gp remove` alleen in dezelfde dimensie en binnen `remove.max-distance` (32); `/gp confirm` bij edit idem met `edit.max-distance` (32), gemeten tot de oude **en** de nieuwe plaats; `/gp claim` alleen in de dimensie waar de blokken vandaan komen. Admins verwijderen altijd: niet in de buurt = kisten bij de trigger; `/gp remove <poort> <speler>` geeft de blokken aan die speler (online, of de offline eigenaar via `/gp claim`). Geen plaats meer voor kisten → de rest wordt bewaard in de database (`gp_pending_returns`) en met `/gp claim` opgehaald: zoveel kisten als er passen, de rest blijft tot de volgende `/gp claim`; herinnering bij inloggen.
- Blokken die niet stabiel kunnen blijven, worden gefilterd; vallende blokken worden vastgezet (mixin).

**Bescherming**
- Onbreekbaar en vuurvast per poort (`/gp set indestructible|fireproof on|off`), standaard aan.
- Vuurvast: geen vuur tegen de poort mogelijk (aansteken, verspreiden, opbranden van buren).
- Het trigger-blok is **niet** beschermd.
- Melding "onbreekbaar" alleen in **dev-modus** (= `/gp devstats` aan voor die speler).

**Groepen en rechten**
- Groepsleden mogen bewerken en herstellen, **niet verwijderen**; alleen de poorteigenaar of admin verwijdert.
- Rechten via fabric-permissions-api (LuckPerms); nodes in `util/Perms.java` en de README-tabel.

**Info en dev**
- Zonder client-mod: selectie als nepblokken, info-venster en dev-paneel in de **scorebord-zijbalk** (alleen pakketten naar die speler, `util/Panels`); de zijbalk past maar 15 regels, dus tijdens een sessie toont ze alleen het info-venster, anders het dev-paneel.
- Info-venster rechtsboven tijdens create/edit (naam/id, blok, trigger, hoeken, blokken x / y, status, bescherming, animatie, redstone, groep).
- `/gp devstats` = dev-paneel + dev-modus (extra meldingen).

**Overig**
- Spelers zonder client-mod krijgen een chattip met klikbare CurseForge-link (`ClientModTip`), hoogstens één keer per login; config `client-mod.tip` = `session` (standaard: eerste `/gp create`/`edit`), `join` of `off`.
- Licentie: **LGPL-3.0-only** (`LICENSE` = LGPL, `COPYING` = GPL; gekozen door de gebruiker).
- Bibliotheek in `gradle.properties` bijgewerkt → ook `THIRD-PARTY-LICENSES.md` en `licenses/` nakijken (zitten in de jar).
- `config.dist.yml` = altijd de standaardconfig van de geïnstalleerde versie (alleen ter info, nooit gelezen, automatisch overschreven bij start/herladen; altijd Engels).
- Herladen: `/gp config reload` (niet `/gp reload`); de gewone `/reload` herlaadt GatesPlus mee (`END_DATA_PACK_RELOAD`), resultaat naar de online admins.
- Configbestanden worden **nooit vanzelf vertaald** (gevraagd door de gebruiker): `config.yml`, `config.dist.yml`, opties die na een update bijkomen en configmeldingen zijn altijd **Engels**. Alleen `/gp config export [en|nl]` schrijft `config.yml` opnieuw met vertaalde uitleg (zonder taal: volgens `language`), met behoud van de waarden; `config_nl.yml` dient alleen daarvoor. Dit moet altijd in beide README's uitgelegd staan. Nieuwe/gewijzigde optie → **zowel** `config.yml` als `config_nl.yml` aanpassen (een test vergelijkt ze); verplaatste optie → `ConfigUpdater.MOVED`.
- Taalbestanden bij een update (`LangUpdater`): niet aangepast door de admin = **overschrijven**; wel aangepast = nooit overschrijven, nieuwe versie klaarzetten als `<taal>.new.yml` en in de log een **manuele actie** melden tot het `.new.yml`-bestand weg is. Herkend aan de hash in `lang/.shipped.properties`.
- De eerste publieke release wordt **`1.0.0-beta`** (nog niet stable). Overal exact dezelfde schrijfwijze: `gradle.properties` (enige bron), jar, git-tag, releasenaam, `CHANGELOG.md`, databaseversie. Versienummer pas wijzigen als de gebruiker het vraagt.
- Config in YAML, opslag SQLite of MySQL. De databaseversie = de app-release die de structuur invoerde (`1.0.0-beta`); een release zonder databasewijziging krijgt geen migratie; databases van testbuilds (1/2/3) worden geweigerd, nooit gewist. Standaardtaal van de meldingen is **Engels** (`language: en`); `nl` en `auto` instelbaar.
- `runClient` gebruikt een vaste naam `Dev` en `-Xmx5G` (gekozen door de gebruiker, 15 GB RAM in de pc).

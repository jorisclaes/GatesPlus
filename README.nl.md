<p align="center">
  <img src="Assets/Logo/gatesplus_logo.png" alt="GatesPlus" width="160">
</p>

# GatesPlus

[English](README.md) | **Nederlands**

Bouw poorten van (bijna) elk blok. Een poort gaat **vloeiend open en dicht met redstone**: zet een hendel, knop of drukplaat op het trigger-blok en de poort schuift rij per rij open. Poorten kunnen onbreekbaar en vuurvast zijn, je kunt ze delen met een groep, en je betaalt ze met echte blokken uit je inventory.

<p align="center">
  <img src="Assets/Media/gate.gif" alt="Een poort die opent en sluit met een hendel" width="640">
</p>

---

## Inhoud

1. [Vereisten](#vereisten)
2. [Installatie](#installatie)
3. [Snel aan de slag](#snel-aan-de-slag)
4. [De selectiebijl en markerblokken](#de-selectiebijl-en-markerblokken)
5. [Commando's](#commandos)
6. [Hoe een poort werkt](#hoe-een-poort-werkt)
7. [Blokken betalen en terugkrijgen](#blokken-betalen-en-terugkrijgen)
8. [Kapot, onvolledig en herstellen](#kapot-onvolledig-en-herstellen)
9. [Bescherming: onbreekbaar en vuurvast](#bescherming-onbreekbaar-en-vuurvast)
10. [Groepen](#groepen)
11. [Info-venster en dev-modus](#info-venster-en-dev-modus)
12. [Rechten (permissions)](#rechten-permissions)
13. [Configuratie](#configuratie)
14. [Opslag: SQLite of MySQL](#opslag-sqlite-of-mysql)
15. [Talen en meldingen aanpassen](#talen-en-meldingen-aanpassen)
16. [Veelgestelde vragen](#veelgestelde-vragen)

---

## Vereisten

| | Versie |
|---|---|
| Minecraft | **26.3** |
| Fabric Loader | 0.20.1 of nieuwer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | voor 26.3 |
| Java | 25 |

> **De mod is nodig op de server; bij de spelers is hij optioneel.** Spelers zonder de mod (gewone vanilla client) kunnen gewoon joinen en alles doen. Met de mod krijg je de mooie extra's:
>
> | | Met client-mod | Zonder client-mod |
> |---|---|---|
> | Selectie | doorzichtige kaders (goud/rood/groen/cyaan) | hoeken als echte markerblokken (gele "1" / rode "2"), groen glas = randen en diamant = trigger als nepblokken die alleen jij ziet; blokken in de weg blijven zichtbaar met een **rode gloei-omlijning** |
> | Info-venster / dev-paneel | HUD-venster rechtsboven | scorebord-zijbalk rechts |
> | Markerblokken | de eigen markerblokken met "1"/"2" op de textuur, ook in je inventory en hand (de server zelf houdt beton) | gele/rode beton met een zwevend "1"/"2" |
>
> Zet een serverbeheerder `session.custom-marker-blocks: true`, dan gebruikt GatesPlus eigen markerblokken met textuur; dan is de mod **wel verplicht bij elke speler** (anders kunnen ze niet joinen). Die spelers zien de tip in het spel nooit; deel de downloadlink dus in je MOTD of op Discord.
>
> **Mod downloaden:** [GatesPlus op CurseForge](https://www.curseforge.com/minecraft/mc-mods/gatesplus). Spelers zonder de mod krijgen deze link als chattip bij hun eerste `/gp create` of `/gp edit` na het inloggen (config `client-mod.tip`).

SQLite, MySQL, YAML en de LuckPerms-koppeling zitten al in de jar; je hoeft niets extra te installeren.

## Installatie

1. Installeer Fabric Loader voor Minecraft 26.3.
2. Zet `gatesplus-<versie>.jar` en Fabric API in de `mods`-map van de server. Spelers mogen dezelfde jar (met Fabric API) in hun eigen `mods`-map zetten voor de mooie extra's; dat hoeft niet.
3. Start de server. Bij de eerste start wordt `config/gatesplus/` aangemaakt met:
   - `config.yml` – alle instellingen (met uitleg erbij),
   - `config.dist.yml` – de standaardconfig van de geïnstalleerde versie, alleen ter info,
   - `gatesplus.db` – de database (bij SQLite),
   - `lang/nl.yml` en `lang/en.yml` – alle meldingen.

## Snel aan de slag

```
/gp create                    start een nieuwe poort, je krijgt de selectiebijl
  linkerklik                  hoek 1 (linksboven)
  linkerklik                  hoek 2 (rechtsonder)
  linkerklik                  op het trigger-blok: het blok dat de poort bedient
/gp set block stone_bricks    kies het blok (optioneel, standaard dirt)
/gp confirm voordeur          bouw de poort
```

Zet nu een hendel op (of naast) het trigger-blok. Hendel aan = poort open, hendel uit = poort dicht.

<p align="center">
  <img src="Assets/Media/selection.png" alt="Een poort selecteren met de client-mod" width="640">
</p>

**Welk gereedschap?** De serverbeheerder kiest met `session.selection-tool`:

| Waarde | Wat je krijgt bij `/gp create` / `/gp edit` | Trigger kiezen |
|---|---|---|
| `both` (standaard) | de selectiebijl; markerblokken haal je met `/gp get markerblock` | derde linkerklik met de bijl, of rechtsklik met marker "3" |
| `axe` | alleen de selectiebijl (`/gp get markerblock` staat uit) | derde linkerklik met de bijl |
| `markers` | meteen de drie markerblokken, geen bijl | rechtsklik op het blok met marker "3" (of kijk ernaar en typ `/gp set trigger`) |

Met alleen markers zet het plaatsen van een marker altijd meteen de hoek, en haalt kapotslaan die hoek weer weg (er is geen bijl om ongedaan te maken).

## Een poort van bestaande blokken

Bouw eerst je muur en maak er daarna een poort van:

1. `/gp create` en **linkerklik op een hoekblok van je muur**. Is dat een [toegestaan blok](#configuratie), dan kiest de klik dat blok zelf en neemt de poort dat materiaal over.
2. Linkerklik op het blok in de andere hoek, en dan op het trigger-blok.
3. `/gp confirm <naam>`. Je betaalt niets.

- **Alles hetzelfde.** Alle blokken in de selectie moeten hetzelfde blok zijn, zonder gaten en in dezelfde richting (bv. boomstammen). Wat niet klopt, wordt rood gemarkeerd. Dubbele slabs en blokken met water erin kunnen niet.
- **Toch een nieuwe poort in de lucht** tegen zo'n blok? Gebruik **sneak + klik** voor de eerste hoek; dan komt de hoek op de lucht ervoor. De tweede hoek volgt vanzelf de eerste.
- **Met markerblokken** werkt het ook: rechtsklik met "1" of "2" op het hoekblok. De marker wordt dan niet geplaatst.
- **Verwijderen** laat de blokken gewoon staan; je krijgt dus niets terug. Staat de poort open, dan komen de blokken eerst terug. Is de opening niet vrij, dan weigert `/gp remove` tot je ze vrijmaakt. Een admin kan altijd verwijderen: blokken die niet terug kunnen, krijgt de admin in de inventory of in kisten.
- **Aanpassen** kan met `/gp edit`, behalve de hoeken. Met `/gp set block` ruil je het materiaal: je betaalt de nieuwe blokken en krijgt de oude terug. Ook die nieuwe blokken blijven staan bij verwijderen.
- **Breekbaar.** Deze poorten kunnen standaard niet onbreekbaar zijn (`existing-blocks.allow-indestructible`), zodat niemand de muur van een ander kan vergrendelen.

> **Voor serverbeheerders:** een speler kan alleen een poort maken van blokken die hij zelf mag breken. GatesPlus controleert de spawn-bescherming en claim-mods die het Fabric-event voor blokken breken gebruiken; andere claim-mods worden niet herkend. Zonder claim-mod weet de server niet van wie een blok is en kan iemand dus ook andermans muur als poort gebruiken. Een admin herstelt dat met `/gp remove`. Met `existing-blocks.enabled: false` zet je de functie uit.

## De selectiebijl en markerblokken

Tijdens `/gp create` of `/gp edit` heb je een gloeiende **houten bijl** (de selectiebijl).

| Actie | Wat er gebeurt |
|---|---|
| **Linkerklik** op een blok | Zet een hoek op het **luchtblok vóór** het vlak waarop je klikt, en plaatst daar het **markerblok** van die hoek (gele "1" of rode "2"), net alsof je de marker zelf zette. Eerste klik = hoek 1, tweede = hoek 2, derde = het **trigger-blok** (het blok zelf waarop je klikt). Hoek 2 verbeteren: eerst rechterklik. Staat daar water of gras, dan zie alleen jij de marker. |
| **Linkerklik** op een toegestaan blok (eerste hoek) | Zet de hoek **op dat blok zelf**: een [poort van bestaande blokken](#een-poort-van-bestaande-blokken). **Sneak + linkerklik** = toch het luchtblok ervoor. |
| **Linkerklik** op een markerblok | Zet de hoek **op het markerblok zelf** (zie hieronder). |
| **Rechterklik** | Haalt het laatst gezette punt weg: eerst het trigger-blok, dan hoek 2, dan hoek 1. De marker van die hoek verdwijnt mee (een marker uit je inventory komt terug als item). |
| **Linkerklik** op een blok van de poort die je bewerkt (`/gp edit`) | Zet de hoek **op dat poortblok**; de marker neemt tijdelijk zijn plaats in (zo zet je een ongedane hoek van een dichte poort terug). Bij confirm/cancel komt het poortblok terug. |
| **Linkerklik** als beide hoeken gezet zijn | Kiest (of verplaatst) het trigger-blok; `/gp set trigger` is niet nodig. Ook zo bij `/gp edit`. |

Je ziet je selectie meteen: hoek 1 **goud**, hoek 2 **rood**, de rand van de poort **groen**, het trigger-blok **felcyaan** met een dikke rand en een pulserende witte omlijning (ook door muren heen). Zodra beide hoeken gezet zijn, zie je ook een **cyaan kader** (alleen lijnen) rond de poort: het gebied waarin het trigger-blok moet liggen (`max-trigger-distance`). Zonder client-mod is dat kader **lichtblauw glas** op de randen, alleen in de lucht. De laag van 1 blok **net buiten** dat gebied kleurt **rood**: daar (en verder) kan het trigger-blok niet staan. De lucht in die laag wordt doorschijnend rood, echte blokken krijgen een rode omlijning zoals blokken in de weg (de dichtste 512). Blokken die het bouwen tegenhouden, worden meteen **rood** gemarkeerd (zonder client-mod: rode gloei-omlijning, ook door muren heen); haal ze weg en de markering verdwijnt vanzelf.

### Markerblokken

Om een hoek midden in de lucht te zetten gebruik je markerblokken:

```
/gp get markerblock
```

Je krijgt er drie: een **gele "1"** (linksboven, hoek 1), een **rode "2"** (rechtsonder, hoek 2) en een **lichtblauwe "3"** (trigger). Met de "3" **rechtsklik je op het trigger-blok** nadat beide hoeken gezet zijn; die marker wordt niet geplaatst en blijft in je inventory, zodat je opnieuw kunt kiezen. Standaard zijn het gele, rode en lichtblauwe betonblokken met een glinster; geplaatst krijgen "1" en "2" een zwevend cijfer erboven. (Met `session.custom-marker-blocks: true` zijn het eigen blokken met het cijfer op de textuur.) Plaats "1" en "2" waar de hoeken moeten komen: **plaatsen zet meteen de hoek**, net alsof je er met de bijl op klikt (klikken met de bijl mag ook). Elk blok zet altijd zijn eigen hoek, in welke volgorde je ze ook plaatst. Een serverbeheerder kan dit uitzetten met `session.marker-sets-corner: false`; dan moet je na het plaatsen nog met de bijl op de marker klikken.

- Er staat altijd hoogstens **één "1" en één "2"**: plaats je een marker opnieuw, dan verdwijnt de oude en verhuist de hoek mee.
- **Bij `/gp edit`** krijgen de hoeken van de poort meteen echte markerblokken, net zoals bij het maken (bij een dichte poort nemen ze tijdelijk de plaats van het poortblok in).
- **Bij `/gp edit` van een dichte poort** staan op de hoeken poortblokken. Rechtsklik dan met een marker **op een blok van die poort**: het poortblok wordt tijdelijk de marker. Bij `/gp confirm`, `/gp cancel` of als je de marker kapotslaat, komt het poortblok terug (je betaalt niets en de poort raakt niet kapot).
- Markerblokken krijg je **alleen tijdens een sessie** (`/gp create` of `/gp edit`).
- Markers ín de poort verdwijnen vanzelf als de poort gebouwd wordt.
- Als de sessie stopt, verdwijnen ongebruikte markers uit je inventory en geplaatste markers uit de wereld.
- Markers kunnen niet verschoven worden met (sticky) pistons en overleven explosies.
- Markers breken in één klik en laten niets vallen: het markeritem komt **terug in je inventory** (tenzij je er van die hoek nog een hebt; een marker die de bijl plaatste, geeft geen item). **Sla je een marker kapot, dan verdwijnt ook die hoek uit je selectie** (en het trigger-blok, zoals bij rechterklik, want zonder volledige poort heeft dat geen zin).

### De bijl en markers zijn vergrendeld

Je kunt de bijl en markerblokken niet droppen, niet in een kist of hopper steken en niet aan een item frame geven. Ze verdwijnen vanzelf bij `/gp confirm`, `/gp cancel`, bij uitloggen, als je doodgaat, of na de **sessie-timeout** (standaard 10 minuten zonder activiteit).

## Commando's

`/gp` en `/gatesplus` zijn hetzelfde. `/gp help` toont een kort overzicht.

### Poorten maken en aanpassen

| Commando | Uitleg |
|---|---|
| `/gp create` | Start een nieuwe poort (je krijgt de bijl). |
| `/gp edit <id \| naam>` | Start een bewerk-sessie voor een bestaande poort; alles wat je met `/gp set` aanpast, wordt pas opgeslagen bij `/gp confirm`. |
| `/gp confirm <naam>` | Bouwt de poort (bij `/gp edit`: `/gp confirm` of `/gp confirm <nieuwe naam>`). |
| `/gp cancel` | Stopt de sessie zonder iets te veranderen. |
| `/gp get markerblock` | Geeft de drie markerblokken (alleen in een sessie; niet als `session.selection-tool: axe`). |

### Instellingen (tijdens `/gp create` of `/gp edit`)

| Commando | Uitleg |
|---|---|
| `/gp set block <blok>` | Het blok van de poort, bv. `stone` of `minecraft:oak_planks`. Zie `/gp list blocks`. |
| `/gp set trigger` | Kies het trigger-blok met de bijl (pas na beide hoeken). Meestal niet nodig: de derde klik doet dit al. |
| `/gp set direction vertical` | Opent van onder naar boven (standaard). |
| `/gp set direction horizontal` | Opent van links naar rechts (richting positieve X of Z). |
| `/gp set direction inverse-vertical` | Opent van boven naar onder. |
| `/gp set direction inverse-horizontal` | Opent van rechts naar links. |
| `/gp set animation enabled \| disabled` | Animatie aan of uit voor deze poort. |
| `/gp set redstone normal \| inverted` | `inverted`: de poort is open **zonder** stroom. |
| `/gp set indestructible on \| off` | Onbreekbaar of breekbaar. |
| `/gp set fireproof on \| off` | Vuurvast of brandbaar. |
| `/gp set group <groep \| none>` | Hang de poort aan een groep, of maak ze weer persoonlijk. |

### Overzicht en beheer

| Commando | Uitleg |
|---|---|
| `/gp list` | Jouw poorten en die van je groepen. Naam **groen** = werkt, **rood** = kapot/onvolledig/trigger weg. |
| `/gp list blocks` | Blokken waarvan je een poort mag maken. |
| `/gp list all` | Alle poorten op de server, met eigenaar (admin). |
| `/gp info [id \| naam]` | Alle details van een poort. Zonder naam in een sessie: de gegevens van je sessie (ook nog niet bevestigde wijzigingen). |
| `/gp repair [id \| naam]` | Vult ontbrekende blokken aan uit je inventory. Zonder naam: de poort die je nu bewerkt. Kan door de server uitgezet of beperkt zijn (`repair`-config). |
| `/gp claim` | Haalt bewaarde blokken op (als er bij verwijderen geen plaats was voor kisten): zoveel kisten als hier passen, de rest blijft bewaard. |
| `/gp remove [id \| naam]` | Verwijdert de poort; je krijgt je betaalde blokken terug (een poort van bestaande blokken blijft staan). Zonder naam: de poort die je nu bewerkt (de sessie stopt). Je moet in de buurt van de poort zijn (`remove.max-distance`). |
| `/gp remove <id \| naam> <speler>` | Admin: verwijdert de poort en geeft de blokken aan die speler, waar die ook is. Kies een online speler, of de eigenaar (ook als die offline is: dan wachten de blokken op `/gp claim`). |
| `/gp config reload` | Herlaadt `config.yml` en de taalbestanden (admin). De gewone `/reload` doet dit ook. |
| `/gp config export [en \| nl]` | Schrijft `config.yml` opnieuw met uitleg in die taal, met behoud van je waarden (admin). |
| `/gp devstats` | Zet de dev-modus aan/uit (admin), zie [hieronder](#info-venster-en-dev-modus). |

### Groepen

| Commando | Uitleg |
|---|---|
| `/gp group create <groep>` | Maakt een groep; jij bent de eigenaar. |
| `/gp group delete <groep>` | Verwijdert de groep; de poorten worden weer persoonlijk van hun eigenaar. |
| `/gp group add <groep> <speler>` | Voegt een online speler toe. Tab-aanvulling toont alleen online spelers die nog geen lid zijn. |
| `/gp group remove <groep> <speler>` | Haalt een lid uit de groep. |
| `/gp group list` | Groepen waar je in zit. |
| `/gp group members <groep>` | Leden van een groep (online/offline). |
| `/gp group gates <groep>` | Poorten van een groep. |
| `/gp group info <groep>` | Leden en poorten in één overzicht. |

### Namen en id's

Elke poort heeft een **id** dat uniek is op de hele server (`#12`) en een **naam** die uniek is binnen jouw eigen poorten of binnen een groep. Overal waar `<id | naam>` staat, mag je ook `groep:naam` gebruiken als dezelfde naam in meerdere groepen voorkomt.

## Hoe een poort werkt

- **Alleen in lucht**, behalve een [poort van bestaande blokken](#een-poort-van-bestaande-blokken). Een nieuwe poort wordt alleen gebouwd waar lucht is (en markerblokken). Staat er iets in de weg, dan zie je die blokken al tijdens het selecteren in het rood en weigert `/gp confirm` tot je ze zelf weggehaald hebt. GatesPlus vervangt of verwijdert nooit bestaande blokken, dus je kunt er niet mee minen.
- **Vorm.** Elke rechthoekige doos: een muur, een vloer (valluik) of een dik blok, binnen de limieten uit de config.
- **Trigger-blok.** Precies één per poort, maximaal `max-trigger-distance` blokken (standaard 5) van de poort. Het mag een gewoon blok zijn waar je een hendel op zet, of zelf een hendel, knop of drukplaat.
- **Standaard dicht.** Zonder stroom op de trigger is de poort dicht; met stroom gaat ze open (of omgekeerd met `/gp set redstone inverted`).
- **Spelers en mobs in de opening.** Wat er gebeurt, kiest de serverbeheerder met `redstone.entity-in-gate`:
  - `suffocate` (standaard): de poort sluit toch; wie erin staat, stikt zoals in vanilla.
  - `push`: de poort sluit toch; wie erin staat, wordt naar de dichtste kant uit de poort geduwd.
  - `wait`: de poort wacht met sluiten tot de opening vrij is.
- **Items en voertuigen** in de opening houden de poort altijd tegen.
- **Een blok in de opening.** De poort sluit **tot aan dat blok** (verticaal: van boven tot op het blok; inverse-vertical: van onder naar boven; horizontaal: tot ertegen) en vervangt het nooit. Wordt het blok weggehaald, dan sluit de poort vanzelf verder. De eigenaar krijgt één melding.
- **Animatie.** Rij per rij: de volgende rij begint pas als de vorige klaar is.
  - Openen (verticaal): van onder naar boven, elke rij trekt zich omhoog terug.
  - Sluiten (verticaal): van boven naar beneden, iets trager dan openen; elke rij wordt een echt blok zodra ze klaar is.
  - Horizontaal: opent van links naar rechts (richting positieve X of Z, dus van de andere kant van de poort gezien gespiegeld).
  - `inverse-vertical` en `inverse-horizontal` doen hetzelfde in de omgekeerde richting: openen van boven naar onder (elke rij trekt zich omlaag terug) of van rechts naar links. Sluiten is altijd het omgekeerde van openen.
  - Een server-admin stelt de totale duur voor nieuwe poorten in met `animation.default-ticks` (20 ticks = 1 seconde). Animaties kunnen ook volledig uit; dan kan niemand ze aanzetten.
- **Trigger vernietigd.** De poort gaat open. Zet je er weer een blok neer, dan werkt ze meteen opnieuw.
- **Zand en grind** blijven gewoon hangen als ze deel zijn van een poort.
- **Poorten aanpassen** kan altijd met `/gp edit`. Bevestigen kan alleen in dezelfde dimensie en binnen `edit.max-distance` blokken (standaard 32) van de poort én van haar nieuwe plaats; admins (`gatesplus.admin.edit`) en `gatesplus.bypass.limits` kunnen dat overal. Een groter of kleiner gat, ander blok of andere trigger: de poort wordt netjes opnieuw gebouwd en je betaalt/krijgt het verschil.

## Blokken betalen en terugkrijgen

Met `require-blocks: true` (standaard) kost een poort echte blokken:

- **Bouwen** haalt de blokken uit je inventory. Heb je er te weinig, dan wordt het deel gebouwd dat je hebt (van onder naar boven) en is de poort **onvolledig**: ze werkt pas als ze af is (`/gp repair`).
- **Verwijderen** geeft de **betaalde** blokken terug. Meer dan 60 blokken (`chest-threshold`)? Dan komen ze in een gewone kist naast je (zo nodig meerdere), die vanzelf verdwijnt zodra ze leeg is. Breek je de kist, dan valt de inhoud er gewoon uit. Is er rond je (3 blokken ver) geen plaats meer voor een kist, dan wordt de rest **bewaard** (ook na een herstart). Ga naar een open plek en typ `/gp claim`: er komen zoveel kisten als er passen, de rest blijft bewaard tot je opnieuw `/gp claim` typt. `/gp claim` werkt alleen in de dimensie waar de blokken vandaan komen. Bij het inloggen krijg je een herinnering.
  - **Dichtbij zijn:** je kunt een poort alleen verwijderen in dezelfde dimensie en binnen `remove.max-distance` blokken (standaard 32), zodat niemand er blokken mee teleporteert. Admins (`gatesplus.admin.remove`) kunnen altijd verwijderen. Zijn ze niet in de buurt, dan komen de blokken in kisten bij het trigger-blok; met `/gp remove <poort> <speler>` kiezen ze zelf wie de blokken krijgt.
- **Creative:** met `creative-free: true` (standaard) bouw je in creative gratis en krijg je bij verwijderen dus ook **niets** terug.
- Met `require-blocks: false` is alles gratis.

## Kapot, onvolledig en herstellen

| Status | Betekenis | Wat te doen |
|---|---|---|
| **OK** | De poort werkt. | – |
| **Onvolledig** | Nog niet alle blokken betaald. Het betaalde deel staat er, de poort werkt niet. | `/gp repair` |
| **Kapot** | Er is een poortblok weg (gebroken, explosie, vuur, piston, ...). De poort blijft **staan zoals ze is**, met het gat, en reageert niet meer op redstone. | `/gp repair`, of zet zelf het juiste blok in het gat (telt meteen). |
| **Trigger ontbreekt** | Het trigger-blok is weg; de poort staat open. | Zet er een blok terug, of kies een nieuw met `/gp edit`. |

Gaat een poort kapot, dan krijgen de eigenaar en alle groepsleden die online zijn een melding in de chat: één keer, tot de poort hersteld is.

`/gp repair` vult de gaten van onder naar boven met blokken uit je inventory. Heb je er te weinig, dan wordt wat je hebt geplaatst en zie je hoeveel er nog ontbreken (`12 / 16`). Zodra alles er weer staat, werkt de poort meteen.

De serverbeheerder kan `/gp repair` beperken:
- `repair.max-distance` – je moet in dezelfde dimensie en binnen zoveel blokken van de poort staan (standaard 32; `0` = overal in die dimensie). Admins (`gatesplus.admin.edit`) en `gatesplus.bypass.limits` kunnen altijd herstellen.
- `repair.command-enabled: false` – het commando staat uit; vul de gaten dan **met de hand** met het juiste blok (meldingen en status zeggen dan "vul met de hand").

## Bescherming: onbreekbaar en vuurvast

Beide staan standaard aan en zijn per poort te wijzigen (`/gp set indestructible`, `/gp set fireproof`).

- **Onbreekbaar:** spelers, explosies en pistons kunnen de poortblokken niet breken of verschuiven. Admins kunnen dit in creative toelaten (`allow-op-break`).
- **Vuurvast:** de blokken branden niet op, er kan geen vuur tegen de poort branden (aansteken lukt niet, bestaand vuur dooft vanzelf) en brandende blokken ernaast verspreiden het vuur niet tot tegen de poort.
- Het **trigger-blok** is bewust niet beschermd.

## Groepen

Met een groep deel je poorten met andere spelers.

- **Leden** mogen poorten van de groep bewerken (`/gp edit`) en herstellen, maar **niet verwijderen**.
- Alleen de **eigenaar van de poort** (of een admin) mag ze verwijderen; alleen de **eigenaar van de groep** beheert de leden.
- Een poortnaam moet uniek zijn binnen de groep; dezelfde naam mag wel als persoonlijke poort bestaan.

## Info-venster en dev-modus

Tijdens `/gp create` en `/gp edit` toont een **venster rechtsboven** (zonder client-mod: in de **scorebord-zijbalk**) alles over de poort waaraan je werkt: naam en id, blok, trigger-blok, hoeken en grootte, blokken (`12 / 16`, en hoeveel je bij je hebt), status, bescherming, animatie, redstone en groep/eigenaar. Alles wordt meteen bijgewerkt.

**Dev-modus** (`/gp devstats`, admin) toont een tweede venster (zonder client-mod: in de zijbalk, maar alleen als je geen create/edit-sessie hebt – tijdens een sessie toont de zijbalk het info-venster; de cijfers staan ook in de chat bij `/gp devstats`) met live serverstatistieken: aantal poorten (geladen/actief/kapot), tijd per tick, controles per seconde, animaties, sessies, database-wachtrij en fouten. In dev-modus krijg je ook extra meldingen, zoals "poort is onbreekbaar", en "poort is kapot" bij elk volgend blok van een poort die al kapot was. Nogmaals `/gp devstats` zet het weer uit.

## Rechten (permissions)

GatesPlus werkt met [LuckPerms](https://luckperms.net/) (via fabric-permissions-api). Zonder permissie-plugin gelden de standaardwaarden.

| Permissie | Standaard | Geeft toegang tot |
|---|---|---|
| `gatesplus.use` | iedereen | create, edit, confirm, cancel, set, list, info, repair, claim |
| `gatesplus.remove` | iedereen | eigen poorten verwijderen |
| `gatesplus.group` | iedereen | `/gp group ...` |
| `gatesplus.get.marker` | iedereen | `/gp get markerblock` |
| `gatesplus.set.animation` | iedereen | `/gp set animation` |
| `gatesplus.set.inverted` | iedereen | `/gp set redstone inverted` |
| `gatesplus.set.indestructible` | iedereen | `/gp set indestructible` |
| `gatesplus.set.fireproof` | iedereen | `/gp set fireproof` |
| `gatesplus.bypass.limits` | operator | limieten negeren (aantal, grootte) |
| `gatesplus.admin.edit` | operator | poorten van anderen bekijken/bewerken, `/gp list all` |
| `gatesplus.admin.remove` | operator | poorten van anderen verwijderen, van overal, en kiezen wie de blokken krijgt |
| `gatesplus.admin.break` | operator | onbreekbare poorten breken in creative (met `allow-op-break`) |
| `gatesplus.admin.reload` | operator | `/gp config reload`, `/gp config export` |
| `gatesplus.admin.devstats` | operator | `/gp devstats` |

## Configuratie

Alles staat in `config/gatesplus/config.yml`. Na een wijziging: `/gp config reload` of `/reload` (behalve `storage`, daarvoor moet de server herstarten).

**Na een update van GatesPlus** worden nieuwe opties automatisch aan je bestaande `config.yml` toegevoegd, met hun standaardwaarde en uitleg. Je eigen waarden en commentaar blijven staan; de vorige versie wordt bewaard als `config.yml.bak`. In de serverlog staat welke opties erbij kwamen.

**Referentiebestand.** `config.dist.yml` bevat altijd de volledige standaardconfig van de geïnstalleerde versie, zodat je kunt vergelijken of een standaardwaarde opzoeken. GatesPlus leest het niet en schrijft het opnieuw bij de start en bij herladen; pas alleen `config.yml` aan. Het is altijd in het Engels.

**Uitleg in het Nederlands.** GatesPlus schrijft zijn configbestanden altijd in het Engels, ook de opties die na een update bijkomen. Alleen een export vertaalt de uitleg:

1. Zet `language: nl` in `config.yml` en typ `/gp config reload`.
2. Typ `/gp config export`: `config.yml` wordt opnieuw geschreven met Nederlandse uitleg.

Je kunt de taal ook zelf opgeven, wat `language` ook is: `/gp config export nl` (of `en` om terug te gaan naar het Engels). Doe na een update opnieuw een export om de uitleg van nieuwe opties te vertalen.

Al je waarden blijven behouden, maar commentaar dat je zelf toevoegde en onbekende opties niet: het vorige bestand wordt bewaard als `config.yml.bak`. De export verandert de taal van de meldingen niet; daarvoor dient `language`. Namen en waarden van opties worden nooit vertaald.

```yaml
language: en                 # en (standaard) | nl | auto (volgt de taal van elke speler)

storage:
  type: sqlite               # sqlite | mysql
  sqlite: { file: gatesplus.db }
  mysql: { host: localhost, port: 3306, database: gatesplus, user: root, password: "", pool-size: 4 }

limits:
  max-gates-per-player: 5
  max-gate-blocks: 256       # maximaal aantal blokken per poort
  max-width: 16
  max-height: 16
  max-depth: 4
  max-trigger-distance: 5    # afstand trigger-blok <-> poort
  max-groups-per-player: 5
  max-members-per-group: 20
  max-concurrent-animations: 50

allowed-blocks:              # blokken waarvan je een poort mag maken
  - minecraft:dirt
  - minecraft:stone
  # ...
non-full-block-whitelist:    # niet-volle blokken die ook mogen (tralies, ruiten, hekken); hoeven niet in allowed-blocks
  - minecraft:iron_bars

session:
  timeout-minutes: 10
  marker-sets-corner: true   # markerblok plaatsen zet meteen de hoek (false = klik erop met de bijl)
  custom-marker-blocks: false # true = eigen markerblokken; dan heeft ELKE speler de client-mod nodig (herstart nodig)
  selection-tool: both       # axe | markers | both – selecteren met de bijl, de markerblokken of allebei

client-mod:
  tip: session               # session | join | off – wanneer spelers zonder client-mod de downloadlink krijgen

defaults:                    # standaardwaarden voor een nieuwe poort
  block: minecraft:dirt
  indestructible: true
  fireproof: true

animation:
  enabled: true              # false = geen enkele poort animeert, niemand kan het aanzetten
  allow-player-toggle: true
  default-enabled: true      # of een nieuwe poort animeert
  default-ticks: 20          # totale duur van de animatie (20 = 1 seconde)
  direction: vertical        # voor nieuwe poorten: vertical | horizontal | inverse-vertical | inverse-horizontal

redstone:
  check-interval-ticks: 4
  allow-inverted: true
  entity-in-gate: suffocate  # suffocate | push | wait (spelers/mobs in de opening bij sluiten)

existing-blocks:             # poorten van blokken die er al staan
  enabled: true              # false = klikken kiest altijd de lucht voor het blok
  allow-indestructible: false # true = deze poorten mogen onbreekbaar zijn

protection:
  allow-op-break: false

repair:
  command-enabled: true      # false = /gp repair uit, poorten alleen met de hand herstellen
  max-distance: 32           # max afstand speler–poort voor /gp repair (0 = overal in dezelfde dimensie)

remove:
  max-distance: 32           # hetzelfde voor /gp remove

edit:
  max-distance: 32           # hetzelfde voor /gp confirm bij /gp edit

materials:
  require-blocks: true
  creative-free: true
  return-on-remove: true
  chest-threshold: 60
```

**Toegestane blokken.** Blokken die niet stabiel kunnen blijven, worden automatisch geweigerd (met een waarschuwing in de serverlog), ook als ze in `allowed-blocks` staan: kisten en andere blokken met inhoud, vloeistoffen, fakkels/bloemen/knoppen, deuren en bedden, blokken die vanzelf veranderen (gras, bladeren, ijs, koper), TNT, redstone-onderdelen en de markerblokken. Zand en grind mogen wel; die worden vastgezet.

## Opslag: SQLite of MySQL

- **SQLite** (standaard): een bestand `config/gatesplus/gatesplus.db`, niets in te stellen.
- **MySQL**: zet `storage.type: mysql`, vul de gegevens in en herstart de server. De tabellen worden automatisch aangemaakt.

De database onthoudt de GatesPlus-release die haar structuur bepaalde (bv. `1.0.0-beta`) en wordt bij een update automatisch bijgewerkt als dat nodig is (bij SQLite wordt eerst een back-up gemaakt).

**Van een testversie van vóór `1.0.0-beta`:** die database wordt geweigerd (en niet gewist). Verwijder eerst je poorten met de oude versie als je de blokken nog nodig hebt, wis dan `gatesplus.db` en herstart.

## Talen en meldingen aanpassen

Alle meldingen staan in `config/gatesplus/lang/nl.yml` en `en.yml`. Je mag de teksten aanpassen (`&a`, `&c`, ... zijn kleuren; `{0}`, `{1}` zijn waarden) en daarna `/gp config reload` doen. Ontbrekende teksten vallen terug op de ingebouwde versie.

**Na een update van GatesPlus** worden taalbestanden die je nooit hebt aangepast, automatisch overschreven met de nieuwe teksten. Een bestand met eigen wijzigingen wordt nooit overschreven: de nieuwe versie komt ernaast te staan als `en.new.yml` of `nl.new.yml`, en de serverlog meldt **MANUAL ACTION REQUIRED** bij elke start of herlaadbeurt. Neem de teksten die je nodig hebt over in je eigen bestand en verwijder het `.new.yml`-bestand, of vervang je bestand erdoor om je wijzigingen te laten vallen. Laat `.shipped.properties` staan: daaraan ziet GatesPlus of je een bestand hebt aangepast.

## Veelgestelde vragen

**Ik krijg mijn blokken niet terug bij `/gp remove`.**
Je bouwde de poort in creative. Met `creative-free: true` is dat gratis en dus krijg je ook niets terug. Zet `creative-free: false` als creative-spelers wel moeten betalen.

**`/gp list` is leeg, maar ik heb een poort gemaakt.**
De poort hoort bij een andere speler (bijvoorbeeld een andere account). Admins zien alle poorten met `/gp list all`.

**De poort gaat niet dicht.**
Er ligt een item of staat een voertuig in de opening (of een speler/dier bij `entity-in-gate: wait`), de poort is kapot/onvolledig (naam is rood in `/gp list`), of de trigger krijgt nog stroom.

**Ik kan geen poort bouwen: "staat in de weg".**
Een nieuwe poort wordt alleen in lucht gebouwd. Wil je een poort maken van een muur die er al staat, klik dan op de blokken van die muur zelf. Haal anders de rood gemarkeerde blokken weg of gebruik markerblokken voor hoeken in de lucht.

## Licentie

GatesPlus valt onder de **GNU Lesser General Public License v3.0** (LGPL-3.0-only). Zie [LICENSE](LICENSE) en [COPYING](COPYING) (de GPL-3.0, waarop de LGPL voortbouwt). De meegeleverde bibliotheken hebben hun eigen licentie, zie [THIRD-PARTY-LICENSES.md](THIRD-PARTY-LICENSES.md).

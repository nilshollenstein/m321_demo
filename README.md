# Asynchrone Kommunikation mit Redis Pub/Sub

Einstiegs-Guide zur offenen Lernsession, Modul 321 – Thema **Asynchrone Kommunikation (Kafka, Redis)**.

Gruppe: _Namen eintragen_ · Repository: <https://github.com/nilshollenstein/m321_demo>

| Branch | Inhalt |
|---|---|
| `main` | Lauffähiges Beispiel für die Demo (dieser Guide) |
| `aufgabe-start` | Starter-Stand der Aufgabe für die Klasse, siehe `AUFGABE.md` |
| `aufgabe-loesung` | Musterlösung der Aufgabe |

---

## 1. Problem

Microservices rufen sich oft direkt per REST auf. Das koppelt sie eng:

- Der Aufrufer **wartet**, bis der andere Service antwortet.
- Ist der andere Service **down**, schlägt auch der Aufrufer fehl.
- Der Aufrufer muss die **Adresse** jedes Empfängers kennen. Soll eine Nachricht an mehrere Services gehen, ruft er jeden einzeln auf.

Bei **asynchroner Kommunikation** schickt ein Service eine Nachricht an einen **Message Broker** und arbeitet sofort weiter. Wer die Nachricht verarbeitet und wann, muss er nicht wissen.

**Wann asynchron statt REST?**

| Asynchron (Broker) | Synchron (REST) |
|---|---|
| Die Antwort wird nicht sofort gebraucht (E-Mail senden, Statistik nachführen) | Der Aufrufer braucht die Antwort sofort, um weiterzumachen (Login, Preis abfragen) |
| Mehrere Services sollen auf dasselbe Ereignis reagieren | Genau ein bekannter Empfänger |
| Lastspitzen sollen abgefedert werden | Einfache Abfrage, Fehler soll sofort sichtbar sein |

## 2. Konzept

Zwei Spring-Boot-Services kennen sich nicht. Sie sprechen nur über **Channels** in Redis miteinander:

```mermaid
flowchart LR
    U([Client / API-Tool]) -- "POST /send" --> P[Publisher :8080]
    P -- "PUBLISH upper / reverse / count / add / time / ping" --> R[(Redis :6379)]
    R -- "SUBSCRIBE" --> S[Subscriber :8081]
    S -- "PUBLISH replies" --> R
    R -- "SUBSCRIBE replies" --> P
    U -- "GET /replies" --> P
    I([Redis Insight :5540]) -. "beobachtet alle Channels" .-> R
```

1. `POST /send {"channel":"upper","content":"hallo"}` → der **Publisher** verpackt den Text als JSON (`ChatMessage`) und publiziert ihn auf den Channel `upper`.
2. Der **Subscriber** hat die Channels `upper`, `reverse`, `count`, `add`, `time`, `ping` abonniert. Der `CommandHandler` entscheidet anhand des Channels, was passiert (`hallo` → `HALLO`).
3. Das Resultat geht auf den Channel `replies`. Der Publisher hat ihn abonniert und speichert die Antwort → `GET /replies`.

**Redis Pub/Sub ist "fire and forget":** Redis gibt eine Nachricht nur an die Clients weiter, die **in diesem Moment** abonniert sind, und speichert sie nicht. `PUBLISH` meldet zurück, wie viele Empfänger es gab (`receivers`).

**Umsetzung in Spring Boot** (`spring-boot-starter-data-redis`, Client Lettuce):

| Klasse | Aufgabe |
|---|---|
| `StringRedisTemplate.convertAndSend(channel, json)` | Senden (= Redis `PUBLISH`) |
| `RedisMessageListenerContainer` + `ChannelTopic` | Abonnieren (= Redis `SUBSCRIBE`), eigene Verbindung, Hintergrund-Thread |
| `MessageListener.onMessage(...)` | Wird für jede eingehende Nachricht aufgerufen |

### Kafka vs. Redis Pub/Sub

| | Redis Pub/Sub | Kafka |
|---|---|---|
| **Persistenz** | Keine. Nachrichten existieren nur im Moment der Zustellung. | Nachrichten werden in ein Log auf Disk geschrieben und bleiben für eine konfigurierbare Zeit erhalten. |
| **Zustellung** | Push an alle, die gerade abonniert sind. At-most-once: höchstens einmal, eventuell nie. | Consumer lesen selbst und merken sich ihre Position (Offset). At-least-once: mindestens einmal, eventuell doppelt. |
| **Offline-Empfänger** | Verpasst alles, was in der Zwischenzeit gesendet wurde | Liest nach dem Neustart ab dem gespeicherten Offset weiter |
| **Mehrere Instanzen** | Jede Instanz bekommt **jede** Nachricht (Fan-out) | Consumer-Gruppe: die Partitionen werden aufgeteilt, jede Nachricht wird pro Gruppe einmal verarbeitet |
| **Betrieb** | Sehr einfach, ein Container, sehr schnell | Aufwändiger (Broker, Topics, Partitionen) |

Zwischenlösung: **Redis Streams** speichern Nachrichten und kennen Consumer-Gruppen, ähnlich wie Kafka.

### Doppelte und verlorene Nachrichten

- **Verloren:** Bei Redis Pub/Sub geht jede Nachricht verloren, wenn der Empfänger gerade nicht läuft oder beim Verarbeiten abstürzt. Dagegen helfen nur ein persistenter Broker (Kafka, Redis Streams) und eine Bestätigung erst **nach** der Verarbeitung (Ack bzw. Offset-Commit).
- **Doppelt:** Wer Verlust verhindern will, sendet bei einem Timeout erneut (Retry). Dann kann dieselbe Nachricht zweimal ankommen. Lösung: **idempotenter Consumer**. Jede Nachricht hat eine eindeutige ID, und der Empfänger merkt sich, welche IDs er schon verarbeitet hat. Genau das üben Sie in der Aufgabe.

## 3. Umsetzung – Beispiel starten

**Voraussetzungen:** Docker Desktop und Git. Java und Maven sind nicht nötig, weil Docker die Services selbst baut.

```bash
git clone https://github.com/nilshollenstein/m321_demo.git
cd m321_demo
docker compose up -d --build      # beim ersten Mal 2–3 Minuten
docker compose ps                 # 4 Container: redis, redisinsight, publisher, subscriber
```

**Ausprobieren** – entweder `openapi.yaml` in Postman, Bruno oder Insomnia importieren oder mit curl:

```bash
curl -X POST localhost:8080/send -H "Content-Type: application/json" -d '{"channel":"upper","content":"hallo bbw"}'
curl localhost:8080/replies       # Antworten beim Publisher
curl localhost:8081/messages      # empfangene Nachrichten beim Subscriber
```

> Windows PowerShell: `curl.exe` statt `curl` verwenden und die Anführungszeichen im JSON escapen (`\"`), oder einfach die OpenAPI-Datei importieren.

**Redis Insight:** <http://localhost:5540> öffnen, EULA bestätigen, Datenbank `redis-demo` wählen → Tab **Pub/Sub** → mit `*` abonnieren. Jetzt ist jede Nachricht live sichtbar. Mit einer installierten Redis-Insight-App verbinden Sie sich auf `localhost:6379`.

**In IntelliJ öffnen:** Ordner öffnen, dann Rechtsklick auf `publisher/pom.xml` und `subscriber/pom.xml` → *Add as Maven Project*.

**Beenden:** `docker compose down`

### Fehlerfälle zum Nachstellen

| Fehlerfall | Befehl | Beobachtung |
|---|---|---|
| Subscriber fällt aus | `docker compose stop subscriber`, dann senden | `receivers: 0`, Nachricht ist endgültig weg, auch nach `docker compose start subscriber` |
| Nachricht zugestellt, aber nicht verarbeitet | `docker compose exec redis redis-cli PUBLISH upper "kein json"` | Redis meldet einen Empfänger, der Subscriber loggt nur einen Fehler, keine Antwort, kein Retry |
| Zwei Instanzen | `docker compose run -d --no-deps --name subscriber-2 subscriber`, dann senden | Beide verarbeiten die Nachricht → zwei Antworten. Aufräumen: `docker rm -f subscriber-2` |
| Redis fällt aus | `docker compose stop redis`, dann senden | `POST /send` hängt rund 60 s, dann HTTP 500. Nach `docker compose start redis` verbinden sich die Services selbst neu. |

## 4. Designentscheid

**Gewählt:** Redis Pub/Sub. **Verworfen:** Kafka.

| | Redis Pub/Sub | Kafka |
|---|---|---|
| Vorteile | Ein Container, kaum Konfiguration, sehr geringe Latenz, Konzept in wenigen Minuten erklärbar | Nachrichten gehen nicht verloren, Wiederholung möglich, Consumer-Gruppen skalieren |
| Nachteile | Kein Speichern, keine Bestätigung, keine Lastverteilung | Mehr Infrastruktur, mehr Konzepte (Partition, Offset), schwerer in 30 Minuten zu vermitteln |

Für eine Lernumgebung und Daten, bei denen ein Verlust nicht schlimm ist, überwiegt die Einfachheit.

**Ungeeignet ist unsere Lösung**, sobald keine Nachricht verloren gehen darf, zum Beispiel bei **Bestellungen oder Zahlungen**: Ist der Bestell-Service eine Sekunde neu gestartet, wären alle Bestellungen aus dieser Sekunde weg. Dort braucht es Kafka, RabbitMQ oder mindestens Redis Streams.

**Geeignet** ist Redis Pub/Sub für flüchtige Live-Daten: Chat-Benachrichtigungen, Live-Statusanzeigen, Cache-Invalidierung.

## 5. Stolpersteine

| Problem | Lösung |
|---|---|
| IntelliJ zeigt viele rote Fehler, `java.ch.bbw.publisher` erscheint als ein Paket | Das Repository enthält zwei Maven-Projekte in Unterordnern. Beide `pom.xml` per *Add as Maven Project* importieren. |
| `POST /send` hängt rund 60 s, wenn Redis nicht läuft | Der Redis-Client wartet standardmässig sehr lange. Mit `spring.data.redis.timeout=2s` schlägt der Request schnell fehl. |
| `receivers` war 2 statt 1 | Redis Insight hatte im Pub/Sub-Tab `*` abonniert und zählt auch als Empfänger. `receivers` sagt nur, **wie viele** zugehört haben, nicht **wer**. |
| Ungültiges JSON verschwindet still | Der Listener fängt die Exception und loggt nur. Bei Pub/Sub gibt es keine Möglichkeit, die Nachricht zurückzugeben. |
| Redis Insight zeigt die vorkonfigurierte Datenbank nicht | Sie erscheint erst, nachdem beim ersten Öffnen die EULA bestätigt wurde. |
| Abo in Redis Insight nach Redis-Neustart weg | Abos gehören zur Client-Verbindung, nicht zu Redis. Spring abonniert automatisch neu, Redis Insight nicht. |

## 6. Quellen

- Redis Pub/Sub: <https://redis.io/docs/latest/develop/interact/pubsub/>
- Redis Streams: <https://redis.io/docs/latest/develop/data-types/streams/>
- Redis `SET` mit `NX`/`EX`: <https://redis.io/docs/latest/commands/set/>
- Redis Insight: <https://redis.io/docs/latest/operate/redisinsight/>
- Spring Data Redis – Pub/Sub: <https://docs.spring.io/spring-data/redis/reference/redis/pubsub.html>
- Spring Boot – Redis: <https://docs.spring.io/spring-boot/reference/data/nosql.html>
- Apache Kafka – Design: <https://kafka.apache.org/documentation/#design>
- Idempotent Consumer Pattern: <https://microservices.io/patterns/communication-style/idempotent-consumer.html>

**KI-Einsatz:** Claude (Anthropic) wurde verwendet für: Code-Review des Beispiels, Testen der Fehlerfälle, die OpenAPI-Datei, die Docker-Compose-Ergänzung (Redis Insight), Entwürfe für diesen Guide sowie Aufgabe und Musterlösung. Alle Inhalte wurden von der Gruppe geprüft. _Bitte ergänzen, falls ihr KI noch anders eingesetzt habt._

---

### Anhang: Demo-Ablauf (max. 10 Minuten)

| Zeit | Teil | Wer |
|---|---|---|
| 2 min | Problem und Architektur (Abschnitt 1 und 2) | _Name_ |
| 3 min | Live: `POST /send` für mehrere Channels, `/replies`, Redis Insight Pub/Sub | _Name_ |
| 3 min | Fehlerfälle: Subscriber stoppen → `receivers: 0`; zweite Instanz → doppelte Antwort | _Name_ |
| 2 min | Designentscheid, Kafka-Vergleich, wann ungeeignet | _Name_ |

**Bezug Modul 321:** _Handlungsziele und Kompetenzen aus der Kompetenzmatrix eintragen._ Das Beispiel zeigt die Kommunikation zwischen verteilten Services über einen Message Broker, die lose Kopplung der Komponenten und den Umgang mit Ausfällen und doppelten Nachrichten.

# Aufgabe: Doppelte Nachrichten abfangen

**Voraussetzung:** Docker Desktop, Git, eine IDE (IntelliJ) · **Grundlage:** `README.md`

## Ausgangslage

Sie sind im Branch `aufgabe-start`. Gegenüber dem Demo-Stand gibt es zwei Neuerungen:

- Jede `ChatMessage` hat eine eindeutige **`id`** (UUID). Eine Antwort trägt die `id` der Nachricht, auf die sie antwortet.
- `POST /send` kennt das Feld **`copies`**. Damit sendet der Publisher **dieselbe** Nachricht (gleiche `id`) mehrfach. Das simuliert einen Publisher, der nach einem Timeout erneut sendet (Retry).

Das Problem: Der Subscriber verarbeitet jede Kopie, als wäre sie neu. Stellen Sie sich vor, der Channel heisst nicht `upper`, sondern `zahlung-ausfuehren`.

## Start

```bash
git clone https://github.com/nilshollenstein/m321_demo.git
cd m321_demo
git switch aufgabe-start
docker compose up -d --build
```

Probieren Sie das Problem aus (oder `openapi.yaml` importieren, Beispiel *duplicates*):

```bash
curl -X POST localhost:8080/send -H "Content-Type: application/json" -d '{"channel":"upper","content":"doppelt","copies":3}'
curl localhost:8080/replies
```

→ Es kommen **drei** Antworten mit derselben `id` zurück.

Nach jeder Code-Änderung den Subscriber neu bauen:

```bash
docker compose up -d --build subscriber
```

## Teil A – Neuer Channel `vowels`

Erweitern Sie den Subscriber so, dass er auf dem Channel **`vowels`** die Vokale (a, e, i, o, u, Gross- und Kleinschreibung) im Text zählt und **`"<Anzahl> vowels"`** zurückschickt.

Beispiel: `Hallo Welt` → `3 vowels`

> Tipp: Schauen Sie in `CommandHandler`. Ein neuer Channel braucht **zwei** Änderungen. Was passiert, wenn Sie nur eine davon machen? Achten Sie auf `receivers`.

## Teil B – Idempotenter Consumer

Erweitern Sie den Subscriber so, dass **jede Nachricht nur einmal verarbeitet wird**, auch wenn sie mehrfach ankommt. Bei `copies: 3` darf genau **eine** Antwort zurückkommen.

Anforderungen:

- Die Erkennung läuft über die `id` der Nachricht.
- Die bereits verarbeiteten IDs werden **in Redis** gespeichert, nicht in einer Java-Collection. Warum, finden Sie in Teil C heraus.
- Die gespeicherten IDs verschwinden nach **10 Minuten** von selbst wieder.
- Ein Duplikat wird im Log sichtbar gemacht (z. B. `Duplicate ignored: <id>`).

> Tipps:
> - Die richtige Stelle ist `IncomingMessageListener.onMessage`.
> - Redis kann einen Schlüssel **nur setzen, wenn er noch nicht existiert**, und ihm gleichzeitig eine Ablaufzeit geben: Befehl `SET key value NX EX 600`.
> - In Spring: `redis.opsForValue().setIfAbsent(key, value, Duration)`. Der Rückgabewert verrät, ob der Schlüssel neu war.
> - Schlüssel-Vorschlag: `processed:<id>`. In Redis Insight sehen Sie im Tab *Browser*, ob die Schlüssel entstehen.

## Teil C – Analyse

Beantworten Sie die Fragen schriftlich (je 2–4 Sätze) und probieren Sie Frage 1 aus.

1. Starten Sie eine zweite Subscriber-Instanz und senden Sie eine Nachricht **ohne** `copies`:
   ```bash
   docker compose run -d --no-deps --name subscriber-2 subscriber
   ```
   Wie viele Antworten kommen jetzt zurück? Im Demo-Stand ohne Ihre Lösung waren es zwei. Erklären Sie den Unterschied. Aufräumen: `docker rm -f subscriber-2`
2. Warum würde ein `HashSet<String>` im Subscriber statt des Redis-Schlüssels **nicht** reichen? Nennen Sie zwei Situationen.
3. Der Subscriber setzt den Schlüssel und stürzt **danach** ab, bevor er die Antwort sendet. Was passiert mit der Nachricht? Wäre das mit Kafka anders?
4. Wozu ist die Ablaufzeit von 10 Minuten gut, und was wäre der Nachteil einer zu kurzen Ablaufzeit?

## Erfolgskriterium

Die Aufgabe ist gelöst, wenn alle vier Punkte erfüllt sind:

1. **Teil A:** `POST /send` mit `{"channel":"vowels","content":"Hallo Welt"}` → in `GET /replies` erscheint genau eine Antwort mit dieser `id` und dem Inhalt `3 vowels`.
2. **Teil B:** `POST /send` mit `{"channel":"upper","content":"test","copies":3}` → in `GET /replies` erscheint zu dieser `id` genau **eine** Antwort (im Starter-Stand sind es drei). Im Subscriber-Log steht zweimal `Duplicate ignored`.
3. In Redis Insight (Tab *Browser*) sind Schlüssel `processed:<id>` mit einer Ablaufzeit (TTL) sichtbar.
4. Die vier Fragen aus Teil C sind beantwortet. Besprechen Sie Ihre Antworten mit uns.

Die Musterlösung liegt im Branch `aufgabe-loesung` – erst nachher anschauen. 😉

**Rückmeldung:** Bitte sagen Sie uns, wo Sie hängen geblieben sind und was unklar war.

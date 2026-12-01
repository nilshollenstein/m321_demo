# Musterlösung

Geänderte Dateien (nur im Subscriber):

- `subscriber/src/main/java/ch/bbw/subscriber/CommandHandler.java`
- `subscriber/src/main/java/ch/bbw/subscriber/IncomingMessageListener.java`

Vergleich mit dem Starter-Stand: `git diff main aufgabe-loesung -- subscriber`

## Teil A – Channel `vowels`

Zwei Änderungen in `CommandHandler`:

```java
public static final List<String> CHANNELS = List.of("upper", "reverse", "count", "add", "time", "ping", "vowels");
...
case "vowels" -> countVowels(content) + " vowels";
...
private long countVowels(String content) {
    return content.toLowerCase().chars().filter(c -> "aeiou".indexOf(c) >= 0).count();
}
```

Fehlt der Eintrag in `CHANNELS`, abonniert der Subscriber den Channel gar nicht. `POST /send` meldet dann `receivers: 0`, und der neue `case` wird nie erreicht. Fehlt nur der `case`, antwortet der Subscriber mit `No reaction defined for channel 'vowels'`.

## Teil B – Doppelte Nachrichten nur einmal verarbeiten

In `IncomingMessageListener.onMessage`, direkt nach dem Einlesen der Nachricht:

```java
Boolean firstTime = redis.opsForValue().setIfAbsent("processed:" + incoming.id(), "1", Duration.ofMinutes(10));
if (!Boolean.TRUE.equals(firstTime)) {
    System.out.println("Duplicate ignored: " + incoming.id());
    return;
}
```

`setIfAbsent` entspricht dem Redis-Befehl `SET processed:<id> 1 NX EX 600`:

- `NX` setzt den Schlüssel nur, wenn er noch nicht existiert. Das Prüfen und Setzen geschieht in **einem** Schritt (atomar), es kann also nie zwei "Gewinner" geben.
- `EX 600` lässt Redis den Schlüssel nach 10 Minuten selbst löschen.
- Rückgabe `true`: erste Kopie, also verarbeiten. Rückgabe `false`: Duplikat, also ignorieren.

`Boolean.TRUE.equals(...)` statt `!firstTime`, weil `setIfAbsent` ein `Boolean`-Objekt zurückgibt, das in Spezialfällen `null` sein kann.

## Teil C – Antworten

**1. Zwei Subscriber-Instanzen:** Es kommt nur noch **eine** Antwort zurück, im Demo-Stand waren es zwei. Redis Pub/Sub liefert die Nachricht weiterhin an beide Instanzen. Beide versuchen aber, denselben Schlüssel `processed:<id>` zu setzen, und nur eine gewinnt. Die andere loggt `Duplicate ignored`. Der gemeinsame Schlüssel in Redis sorgt also dafür, dass genau eine Instanz arbeitet, ähnlich wie eine Consumer-Gruppe in Kafka. Bei jeder Nachricht kann eine andere Instanz gewinnen.

**2. Warum kein `HashSet`?**
- **Mehrere Instanzen:** Jede Instanz hätte ihr eigenes Set und wüsste nicht, was die andere schon verarbeitet hat. Beide würden die Nachricht verarbeiten.
- **Neustart:** Das Set liegt im Arbeitsspeicher und ist nach einem Neustart leer. Eine erneut gesendete Nachricht würde nochmals verarbeitet.
- Zusätzlich wächst ein Set ohne Aufräumen unbegrenzt.

**3. Absturz nach dem Setzen des Schlüssels:** Die Nachricht ist **verloren**. Der Schlüssel sagt "schon verarbeitet", eine erneut gesendete Kopie wird ignoriert, aber die Antwort wurde nie gesendet. Das ist At-most-once-Verhalten. Bei Kafka würde der Consumer den Offset erst **nach** der Verarbeitung speichern. Nach dem Neustart liest er die Nachricht nochmals (At-least-once), und die Duplikat-Erkennung verhindert dann, dass sie zweimal wirkt. Eine sauberere Lösung setzt den Schlüssel erst nach erfolgreicher Verarbeitung oder führt beides in einer Transaktion aus.

**4. Ablaufzeit:** Ohne Ablaufzeit würden die Schlüssel in Redis unbegrenzt wachsen und Speicher belegen. Die Ablaufzeit muss aber **länger als das Zeitfenster für Retries** sein: Kommt eine Kopie erst an, nachdem der Schlüssel abgelaufen ist, wird sie wieder verarbeitet.

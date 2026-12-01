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

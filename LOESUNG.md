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

In `IncomingMessageListener`:

```java
private final Set<String> processedIds = ConcurrentHashMap.newKeySet();
...
// direkt nach dem Einlesen der Nachricht
if (!processedIds.add(incoming.id())) {
    System.out.println("Duplicate ignored: " + incoming.id());
    return;
}
```

- `add` gibt `true` zurück, wenn die ID neu ist, also verarbeiten. Bei `false` war die ID schon drin: Duplikat, also ignorieren.
- Prüfen und Eintragen passieren in **einem** Aufruf. Kommen zwei Kopien gleichzeitig an, kann nur eine gewinnen.
- `ConcurrentHashMap.newKeySet()` statt `HashSet`: Der `RedisMessageListenerContainer` ruft `onMessage` auf mehreren Threads gleichzeitig auf, und ein normales `HashSet` ist dafür nicht sicher.
- Die Prüfung steht **vor** `received.add(...)`, damit Duplikate auch nicht in `GET /messages` erscheinen.

**Grenzen dieser Lösung:** Das Set liegt im Arbeitsspeicher. Nach einem Neustart des Subscribers ist es leer, mehrere Subscriber-Instanzen haben je ihr eigenes Set, und es wächst, solange der Service läuft.

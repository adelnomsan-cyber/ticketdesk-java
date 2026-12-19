# TicketDesk – deutsche Fassung

Diese Datei enthält die deutsche Kurzfassung für das README, den Absatz für Lebenslauf und Anschreiben sowie
den Satz zur Ausbildungsrichtung. Die englische Fassung steht in [README.md](README.md).

---

## Kurzfassung für das README

**Zweck:** TicketDesk bildet einen internen IT-Support ab: Beschäftigte melden Anfragen, das Support-Team
übernimmt und bearbeitet sie, die Administration verwaltet Konten und Kategorien. Unübersichtliche
E-Mail-Verläufe werden durch einen nachvollziehbaren Workflow ersetzt.

**Stand:** Das MVP ist umgesetzt und getestet. `./mvnw verify` führt 37 automatisierte Tests gegen eine echte
PostgreSQL-Datenbank aus; der letzte Lauf endete mit 37 von 37 bestandenen Tests (0 Fehler, 0 übersprungen).
Die Anwendung läuft lokal über `docker compose up --build` oder mit einer eigenen PostgreSQL-Instanz. Eine
öffentlich erreichbare Instanz gibt es nicht: Eine Spring-Boot-Anwendung mit PostgreSQL braucht einen Server,
der für dieses Portfolio-Projekt nicht betrieben wird. Die veröffentlichte GitHub-Pages-Seite ist ein
statischer Rundgang mit Screenshots, nicht die laufende Anwendung.

**Funktionsumfang:** Anmeldung mit Sitzung und Rollen (Anfragende, Agenten, Administration), Ticket-Erfassung
mit automatisch vergebener Referenz und Frist, Suche, Filter und Seitenaufteilung, Übernahme durch Agenten,
Statusübergänge nach festen Regeln, öffentliche Kommentare und interne Notizen, Wiedereröffnung durch
Anfragende innerhalb von sieben Tagen, SLA-Auswertung mit offenen und überfälligen Tickets sowie mittlerer
Bearbeitungszeit je Priorität, Prüfpfad für Status- und Zuständigkeitsänderungen, Anhänge an Tickets (Screenshots, Logs, PDF, ZIP; der Typ wird
an den Bytes geprüft, nicht an der Dateiendung) und eine auf die Administration beschränkte CSV-Auswertung.

**Stack:** Java 21 (LTS), Spring Boot 3.5 mit Spring MVC, Spring Security und Spring Data JPA, PostgreSQL 16,
Flyway, Thymeleaf mit Bootstrap, Maven Wrapper, JUnit 5, MockMvc, Testcontainers. Für die Tests wird
Testcontainers verwendet, wenn ein Docker-Dienst erreichbar ist; andernfalls startet dieselbe Testsuite über
embedded-postgres die gleichen PostgreSQL-Binaries, damit sie auch ohne Docker vollständig läuft.

**Sicherheit:** Argon2id für Passwort-Hashes, CSRF-Schutz auf allen schreibenden Anfragen, Sitzungs-Cookies mit
HttpOnly und SameSite, serverseitige Berechtigungsprüfung im Service (nicht im Template), atomare Übernahme
eines Tickets per bedingtem UPDATE und optimistische Sperre für Statusänderungen. Interne Notizen werden
Anfragenden niemals ausgeliefert; ein fremdes Ticket antwortet mit 404 statt mit 403.

---

## Für Lebenslauf und Anschreiben

TicketDesk ist ein Portfolio-Projekt für den IT-Support: eine Service-Desk-Anwendung mit Java, Spring Boot und
PostgreSQL, die interne Support-Anfragen in einem nachvollziehbaren Workflow bündelt statt in E-Mail-Verläufen.
Im Mittelpunkt stehen rollenbasierte Rechte für Anfragende, Agenten und Administration, festgelegte
Statusübergänge mit Fristen je Priorität und ein Prüfpfad, der Änderungen an Status und Zuständigkeit sichtbar
macht. Die Oberfläche wird serverseitig gerendert, damit der Schwerpunkt auf der Backend-Logik bleibt. Das
Projekt zeigt, wie Berechtigungen serverseitig erzwungen, Statusübergänge zentral geprüft und Konflikte bei der
gleichzeitigen Übernahme eines Tickets sauber behandelt werden: Die Übernahme läuft als atomare
Datenbank-Aktualisierung, sodass von zwei gleichzeitigen Anfragen genau eine gewinnt und die zweite eine
verständliche Konfliktmeldung erhält. Die zugehörigen Akzeptanztests sind im Repository nachvollziehbar.

Eigener Beitrag: [von Adel zu ergänzen, zum Beispiel: "Aufbau des Berechtigungs- und Rollenkonzepts,
Festlegung der Statusregeln und Prüfung der Tests."]

## Ausbildungsrichtung

TicketDesk stützt die Bewerbung auf die Fachrichtung Anwendungsentwicklung des Ausbildungsberufs
Fachinformatiker/in, weil Anforderungsanalyse, Backend-Programmierung, Berechtigungskonzepte und
Qualitätssicherung darin in einem zusammenhängenden System zusammenkommen.

---

## Hinweise zur verwendeten Fassung

Die Texte stammen aus dem Entwurf "Portfolio-Texte für die Bewerbung, Fassung 3", Stand vor der Umsetzung.
Für dieses Repository wurden sie an den tatsächlichen Stand angepasst:

- Aussagen im Konjunktiv ("soll zeigen", "soll bündeln") stehen jetzt in der Gegenwartsform, weil das
  Beschriebene umgesetzt und getestet ist.
- "Testcontainers" bleibt als Testweg genannt, ergänzt um den Rückfall auf embedded-postgres. Beides startet
  eine echte PostgreSQL-Datenbank; ohne den Zusatz wäre die Aussage für Rechner ohne Docker falsch.
- Der Absatz nennt keine Laufzeiten, Messwerte oder Bewertungen, die nicht gemessen wurden. Die einzige Zahl
  ist das Testergebnis aus dem letzten Lauf (37 von 37 Tests).
- Eine Veröffentlichung als laufende Anwendung wird nicht behauptet; genannt werden Repository und die
  statische Rundgangsseite.
- Der Satz zum eigenen Beitrag fehlt weiterhin bewusst: Er lässt sich nur von Adel selbst wahrheitsgemäß
  formulieren.

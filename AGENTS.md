# AGENTS.md

## Stack

Spring Boot **4.2.0** · Java **21** (`maven.compiler.release=21`) · embedded
Tomcat · Spring MVC · Thymeleaf · Spring Data JPA · H2.

Base package: `com.deltavet` · artifactId: `agendamiento` · application name:
`deltavet`.

This is a server-rendered MVC application; there is no REST API.

## Commands — always use `./mvnw`

Maven is not installed globally. The wrapper downloads Maven 3.10.0 when first
run; `maven-wrapper.jar` is intentionally gitignored.

| Task | Command |
| --- | --- |
| Run locally on port 8080 | `./mvnw spring-boot:run` |
| Run on another port | `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=9090` |
| **Full quality gate** | `./mvnw verify` |
| Run all tests | `./mvnw test` |
| Run test class | `./mvnw test -Dtest=DeltaApplicationTests` |
| Run one test method | `./mvnw test -Dtest=DeltaApplicationTests#contextLoads` |
| Apply formatting | `./mvnw spotless:apply` |
| Package | `./mvnw package` |
| Run packaged app | `java -jar target/agendamiento-0.0.1-SNAPSHOT.jar` |
| Clean build output | `./mvnw clean` |

`./mvnw verify` is the full gate: it compiles, tests, checks formatting,
Checkstyle, and SpotBugs. `./mvnw test` does not run the quality plugins.
There is no CI workflow in this repository yet.

## Current application

- `DeltaApplication` is the Spring Boot entry point. Components in
  `com.deltavet.*` are discovered automatically.
- `/` renders the home page (`templates/inicio.html`).
- `/citas/crear` renders the appointment form. It collects client, pet, and
  appointment data in separate sections and creates all three records on
  submission; it does not look up existing clients or pets.
- `/citas/` renders the appointment directory (`templates/citas/lista.html`).
- `/reportes` (receptionist only) filters appointments by branch, period,
  status, and service; `/reportes/descargar` exports the same query as CSV.
- Rescheduling (`POST /citas/{id}/reprogramar`) requires a reason and a future
  date, moves the `Cita` to `EstadoCita.REPROGRAMADA`, stores the previous date and the reason, and creates a
  `Notificacion` for the client. Opening `/citas/mis-citas` shows and marks the
  client's unread notices; `NavigationAdvice` exposes the unread count for the
  menu badge.
- Doctors: `UserRole.DOCTOR`, `Doctor` (name, active flag, branches) linked to a
  `UserAccount`; `Cita` has a nullable `doctor` and an `observacion`. Reception
  creates doctors at `/doctores` (`DoctorService`) and assigns them with
  `POST /citas/{id}/doctor` (`CitaService.asignarDoctor`: active appointment,
  active doctor covering the branch, no other appointment at that time).
  Clients never choose a doctor. Doctors use `/doctor/citas` (`AtencionService`):
  only their own appointments; from the start time they can finish (note
  required) or mark a no-show, and edit the note afterwards. Reception cannot
  mark "atendido" when a doctor is assigned. Rescheduling keeps the doctor only
  if free at the new time. `Cita.fechaHora` has no `@Future` on purpose: Hibernate
  would reject the update that attends a past appointment (the booking form
  validates it). `config/DoctorPruebaDataLoader` is opt-in
  (`deltavet.doctor-prueba.habilitado`).
- Clients cancel or reschedule their own appointments from `/citas/mis-citas`
  (`POST /citas/mis-citas/{id}/cancelar` and `/reprogramar`, `CLIENTE` only).
  `CitaService` holds the logic for both roles: reception (`clienteId == null`)
  needs a reason and notifies the client; a client needs ownership, a pending or
  rescheduled status and a future date. `static/js/reprogramar.js` loads the free
  times when a date is picked (reports and Mis citas).
- Bookable times: `HorarioDisponible` (branch + start, unique together) is
  published by reception at `/disponibilidad` (`DisponibilidadService`). A time
  is free while no `Cita` other than `CANCELADA` has the same branch and time;
  it has no status of its own. Booking (`POST /citas`) and rescheduling accept
  only published, free times and lock the row with `bloquear(...)`.
  `GET /citas/horarios` returns the `opciones` Thymeleaf fragment that the
  booking form loads with `fetch`. `config/HorarioDataLoader` publishes sample
  times only when `deltavet.disponibilidad.datos-ejemplo=true`.
- `/h2-console` exposes the H2 web console during local development.
- `application.properties` configures the app name, H2 in-memory database,
  JPA schema updates, SQL logging, H2 console, and Thymeleaf caching.
- H2 JDBC URL: `jdbc:h2:mem:veterinaria`; username `sa`, no password. Data is
  ephemeral and is lost when the application stops.
- `ValidationMessages.properties` contains Spanish Bean Validation messages.
  Field errors are rendered below their form controls; `aria-invalid` is
  omitted before validation and reflects each field's result after a failed
  submission.
- The appointment submission is transactional and rejects another active
  appointment at an already-booked date and time in the same branch.
- `config/SedeDataLoader` loads two sample branches (Medellín and Bogotá, with
  placeholder addresses) when the table is empty.

## Domain model

- `Cliente` stores name, DNI, and telephone number. It has a one-to-many
  relationship with pets and appointments.
- `Mascota` stores name, breed, species, and birth date; each pet belongs to
  one client and can have multiple appointments.
- `Sede` stores a branch name and address.
- `Cita` belongs to one client, one pet, and one branch, and stores service
  type, date/time, and status.
- Enum display labels are Spanish; Java type, field, and method names are
  English.

## Spring Boot 4 notes

- Use `spring-boot-starter-webmvc` and `spring-boot-starter-webmvc-test`;
  avoid the deprecated `spring-boot-starter-web`.
- The project uses Spring Data JPA, Jakarta Bean Validation, and H2. The H2
  console is explicitly enabled in `application.properties`; it does not rely
  on DevTools.
- Spring Boot 4 uses Jackson 3 (`tools.jackson.databind.*`) if JSON support is
  added. Do not introduce Jackson 2 imports.
- Test dependencies use Boot 4's module-specific test starter. Consult
  `pom.xml` before adding another test starter.
- Mockito dynamic-agent warnings on JDK 21 may appear during tests; they are
  harmless unless the test process exits unsuccessfully.

## Quality and style

- Java formatting is owned by Spotless with palantir-java-format. Use
  `./mvnw spotless:apply`; do not hand-format against it.
- Use four spaces, no tabs, sorted imports, and no wildcard imports.
- Do not add formatting rules such as `Indentation`, `LineLength`, or
  `WhitespaceAround` to Checkstyle. Spotless owns formatting.
- Checkstyle configuration is `config/checkstyle/checkstyle.xml`;
  SpotBugs exclusions are in `config/spotbugs/exclude.xml`.
- Checkstyle modules belong under `TreeWalker`, not directly under `Checker`.
- `MissingJavadocType` is currently a warning. SpotBugs excludes
  `EI_EXPOSE_REP` and `EI_EXPOSE_REP2` for entity/DTO getters.
- Java identifiers and comments are English. User-facing text is Spanish.
- Commit messages follow the repository's Conventional Commit style, for
  example `core: configure DeltaVet project and dependencies`.
- Before creating any commit, check that `README.md` reflects the changes;
  update it when needed and include the documentation update with the relevant
  work unit.
- `.gitattributes` pins `/mvnw` to LF and `*.cmd` to CRLF; do not normalize
  line endings.
- `HELP.md` and `.idea/` are intentionally gitignored.

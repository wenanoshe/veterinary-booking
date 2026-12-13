# DeltaVet

Aplicación web para agendar citas veterinarias. Incluye registro e inicio de
sesión de clientes, acceso de recepción con roles, reserva de citas y una
consola web para consultar la base de datos H2.

## Requisitos

| Herramienta | Versión |
| --- | --- |
| JDK | 21 o superior |
| Maven | No hace falta instalarlo; usa `./mvnw` |

## Preparar y ejecutar

```bash
git clone git@github.com:wenanoshe/veterinary-booking.git
cd veterinary-booking
./mvnw spring-boot:run
```

La aplicación inicia en <http://localhost:8080>.

| Ruta | Resultado |
| --- | --- |
| `/` | Página de inicio |
| `/registro` | Registro de clientes |
| `/acceso` | Inicio de sesión para clientes y recepción |
| `/citas/crear` | Formulario autenticado para agendar una cita |
| `/citas/mis-citas` | Citas del cliente autenticado |
| `/citas/` | Vista vacía temporal de recepción |
| `/disponibilidad` | Publicar y revisar los horarios disponibles (recepción) |
| `/doctores` | Crear y administrar doctores (recepción) |
| `/doctor/citas` | Agenda del doctor: sus citas, estado y observación |
| `/reportes` | Reporte de citas con filtros y descarga CSV (recepción) |
| `/h2-console` | Consola web de H2 |

El DNI es el usuario de acceso del cliente. El registro puede crear un cliente
nuevo o asociar una cuenta a un cliente creado previamente por recepción si
coinciden el DNI, nombre y teléfono.
Después de iniciar sesión, cada cuenta se dirige automáticamente a su espacio
según su rol. El acceso de ambos roles se realiza desde `/acceso`.

La cuenta de recepción se crea automáticamente al iniciar por primera vez.
Para desarrollo local, el usuario y contraseña predeterminados son
`recepcionista` / `recepcionista123`. Configúralos antes del arranque mediante
`DELTAVET_RECEPCIONISTA_USUARIO` y `DELTAVET_RECEPCIONISTA_PASSWORD`; cambia la
contraseña predeterminada fuera del entorno local. Si la cuenta ya existe, el
arranque no sobrescribe su contraseña.

Para cambiar el puerto:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=9090
```

## Base de datos H2

La aplicación configura H2 en memoria con la URL `jdbc:h2:mem:veterinaria`.
Abre <http://localhost:8080/h2-console> mientras la aplicación esté corriendo
sin iniciar sesión. La consola está abierta para este entorno local; Conecta con:

| Campo | Valor |
| --- | --- |
| JDBC URL | `jdbc:h2:mem:veterinaria` |
| Usuario | `sa` |
| Contraseña | vacía |

La base solo existe mientras la aplicación está ejecutándose; sus datos se
pierden al detenerla.

## Dominio y flujo de citas

- `Cliente` tiene nombre, DNI y teléfono.
- `Mascota` tiene nombre, raza, especie y fecha de nacimiento, y pertenece a
  un cliente.
- `Sede` tiene nombre y dirección. Al arrancar se cargan dos sedes de ejemplo
  (Medellín y Bogotá, con direcciones ficticias).
- `Cita` relaciona un cliente, una mascota y una sede, y almacena tipo de
  servicio, fecha y hora y estado.
- Recepción puede seleccionar un cliente nuevo o existente y una mascota
  nueva o existente. Los clientes autenticados solo pueden agendar para su
  propia cuenta y sus mascotas.
- Los clientes solo consultan sus propias citas; la vista del directorio está
  temporalmente vacía mientras se implementa.
- Las contraseñas de clientes y recepción se almacenan con BCrypt.
- Los campos obligatorios se validan en servidor. Los errores aparecen debajo
  del campo correspondiente, en español, y el formulario expone su estado con
  `aria-invalid`.
- Elegir una sede es obligatorio. No se permite agendar dos citas activas a la
  misma hora en la misma sede.
- No se permite agendar dos citas activas a la misma hora.

## Reportes

Recepción puede consultar las citas por sede, periodo (ambos días incluidos),
estado y servicio, ver los totales y descargar el resultado en CSV (separado
por `;`). La descarga solo se ofrece cuando hay resultados. También se filtra
por doctor (o por citas "Sin asignar"), la tabla muestra el doctor de cada cita y
el CSV incluye esa columna. El doctor no tiene acceso a Reportes.

## Disponibilidad de citas

Las citas solo se pueden agendar en horarios que recepción publicó antes, tanto
para clientes como para recepción. En `/disponibilidad`, recepción publica
horarios de **un día** o de **una semana o rango** (hasta 31 días, con los días
de la semana que elija), indicando sede, hora de inicio y fin y la duración fija
de cada turno (15, 20, 30, 45 o 60 minutos). Repetir una carga no duplica
horarios, y los horarios pasados se omiten. Desde la misma pantalla se pueden
revisar los 7 días siguientes, marcados como libres u ocupados, y quitar los
libres.

Un horario está libre mientras no exista una cita activa en esa sede y hora, así
que cancelar una cita lo libera sola. El formulario de agendar pide sede y fecha
y muestra solo los horarios libres; el servidor vuelve a comprobarlo al guardar.
Al reprogramar, la nueva fecha también debe ser un horario publicado y libre de
la misma sede.

Al arrancar no hay horarios publicados, así que nadie puede agendar hasta que
recepción los cargue. Para demos locales, poner
`deltavet.disponibilidad.datos-ejemplo=true` en `application.properties`
publica los próximos 14 días (lunes a viernes, de 8:00 a 17:00, cada 30
minutos) en todas las sedes si la tabla está vacía.

## Doctores

Los doctores tienen su propia cuenta; no se registran solos. Recepción los crea
en `/doctores` (nombre, usuario, contraseña inicial y las sedes donde atienden),
puede cambiar sus sedes y desactivarlos. **El cliente no elige doctor:**
recepción lo asigna desde la columna "Doctor" de Reportes, y el cliente ve el
nombre en "Mis citas" y recibe un aviso al asignarlo.

Reglas de la asignación: la cita debe estar pendiente o reprogramada, el doctor
activo y con esa sede, y sin otra cita a la misma hora (aunque sea en otra
sede). Al reprogramar se conserva el doctor si está libre a la nueva hora; si no,
la cita queda sin doctor. Desactivar un doctor o quitarle una sede deja sin
doctor sus citas próximas, y un doctor desactivado no puede iniciar sesión. Si
una cita tiene doctor, recepción ya no puede marcarla como atendida.

Al iniciar sesión el doctor entra en **Mi agenda** (`/doctor/citas`): ve solo sus
citas, por defecto desde hoy y con filtros de fecha y estado. Desde la hora de la
cita puede marcarla como **Finalizada** (la observación es obligatoria) o como
**Sin asistencia** (observación opcional), y después puede editar la
observación. El cliente no ve la observación. Hoy hay una cita por horario y
sede: el doctor es un dato de la cita, no amplía la capacidad.

Las cuentas de doctor nuevas usan la contraseña que fija recepción, porque
todavía no existe cambiar contraseña. Para demos locales, poner
`deltavet.doctor-prueba.habilitado=true` crea al doctor **usuario `987654321`**,
contraseña **`prueba123`**, en todas las sedes. Es una contraseña pública: nunca
habilitarlo fuera de pruebas locales.

## Usuario de prueba

Para probar como cliente sin registrarse cada vez (H2 se vacía al reiniciar),
poner `deltavet.usuario-prueba.habilitado=true` en `application.properties`, o
arrancar con `./mvnw spring-boot:run -Dspring-boot.run.arguments=--deltavet.usuario-prueba.habilitado=true`.
Se crea el cliente **DNI `123456789`**, contraseña **`prueba123`**, sin mascotas ni
citas. La contraseña es pública: nunca habilitarlo fuera de pruebas locales.

## Reprogramación de citas

El cliente puede **cancelar** o **reprogramar** sus propias citas desde "Mis
citas", mientras estén pendientes o reprogramadas y todavía no hayan pasado. Al
reprogramar elige una fecha y luego uno de los horarios libres de la sede de esa
cita; el motivo es opcional (si lo deja vacío se guarda "Reprogramada por el
cliente"). Cancelar pide confirmación y libera el horario. Un cliente no puede
tocar citas ajenas, y no se le avisa de sus propios cambios.

Al reprogramar una cita, recepción debe escribir un motivo (hasta 500
caracteres) y la nueva fecha debe ser futura. La cita pasa al estado
**Reprogramada** (un estado propio, que también se puede filtrar en reportes) y
guarda la fecha anterior y el motivo, que "Mis citas" muestra junto a la cita.
Una cita reprogramada sigue activa: recepción puede reprogramarla de nuevo,
atenderla o cancelarla. El cliente recibe además una
notificación dentro de la aplicación: aparece un contador en el menú hasta que
abre "Mis citas", donde se muestra el aviso y se marca como leído. Solo se
conserva la última reprogramación, y no se envían correos ni mensajes.

## Pruebas y calidad

```bash
./mvnw test       # Ejecutar pruebas
./mvnw verify     # Compilar, probar, formatear, aplicar lint y analizar bugs
```

`verify` es el gate completo del proyecto. Para aplicar el formato Java:

```bash
./mvnw spotless:apply
```

Los controles están configurados en `pom.xml`, `config/checkstyle/checkstyle.xml`
y `config/spotbugs/exclude.xml`. No hay workflow de CI configurado actualmente.

## Estructura principal

```text
src/main/java/com/deltavet/
  DeltaApplication.java
  config/                     Seguridad y carga de sedes y horarios de ejemplo
  controller/                 Controladores MVC de inicio y citas
  model/                      Cliente, Mascota, Sede, Cita, cuenta y roles
  repository/                 Repositorios Spring Data JPA
  service/                    Registro, autenticación y cuenta inicial
src/main/resources/
  application.properties      Configuración de H2 y JPA
  ValidationMessages.properties
  static/                     CSS, framework visual y logo
  templates/                  Vistas Thymeleaf
src/test/java/com/deltavet/
  DeltaApplicationTests.java  Pruebas de contexto y flujo web
  SedeTests.java              Pruebas de selección de sede
  ReporteTests.java           Pruebas de reportes
  ReprogramacionTests.java    Pruebas de reprogramación y avisos
  DisponibilidadTests.java    Pruebas de horarios disponibles
  DoctorTests.java            Pruebas del rol de doctor
  UsuarioPruebaTests.java     Pruebas del usuario de prueba
  MisCitasAccionesTests.java  Pruebas de cancelar y reprogramar del cliente
```

## Tecnologías

- Java 21 y Spring Boot 4.2.0
- Spring MVC con Thymeleaf
- Spring Data JPA y H2
- Jakarta Bean Validation
- Maven Wrapper

# DeltaVet

Aplicación web para agendar citas veterinarias. El formulario registra los
datos del cliente, su mascota y la cita; cada envío crea los tres registros y
los relaciona. Incluye validación en español y una consola web para consultar
la base de datos H2.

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
| `/citas/crear` | Formulario para agendar una cita |
| `/citas/` | Directorio de citas |
| `/h2-console` | Consola web de H2 |

Para cambiar el puerto:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=9090
```

## Base de datos H2

La aplicación configura H2 en memoria con la URL `jdbc:h2:mem:veterinaria`.
Abre <http://localhost:8080/h2-console> mientras la aplicación esté corriendo
y conecta con:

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
- El formulario captura los datos de las tres entidades en secciones
  separadas. No busca clientes o mascotas existentes.
- Los campos obligatorios se validan en servidor. Los errores aparecen debajo
  del campo correspondiente, en español, y el formulario expone su estado con
  `aria-invalid`.
- Elegir una sede es obligatorio. No se permite agendar dos citas activas a la
  misma hora en la misma sede.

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
  config/                     Carga de las sedes de ejemplo
  controller/                 Controladores MVC de inicio y citas
  model/                      Cliente, Mascota, Sede, Cita y enums
  repository/                 Repositorios Spring Data JPA
src/main/resources/
  application.properties      Configuración de H2 y JPA
  ValidationMessages.properties
  static/                     CSS, framework visual y logo
  templates/                  Vistas Thymeleaf
src/test/java/com/deltavet/
  DeltaApplicationTests.java  Pruebas de contexto y flujo web
  SedeTests.java              Pruebas de selección de sede
```

## Tecnologías

- Java 21 y Spring Boot 4.2.0
- Spring MVC con Thymeleaf
- Spring Data JPA y H2
- Jakarta Bean Validation
- Maven Wrapper

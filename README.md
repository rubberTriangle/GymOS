# GYM OS (Android)

Kotlin + Jetpack Compose. Sin conexión, datos en SQLite en el teléfono.

## Abrir
1. Descomprime y en Android Studio: File > Open > carpeta GymOS.
2. Espera a la sincronización de Gradle (la primera descarga dependencias).
3. Pulsa Run.

Pensado para AGP 9.3.0 (Gradle 9.5.0), JDK 17 o superior, compileSdk 37.1 y minSdk 26.
Si tu Android Studio propone otra versión de AGP, cambia solo la línea de build.gradle.kts.

## Pruebas
    ./gradlew testDebugUnitTest

## Estructura (app/src/main/java/com/rubbertriangle/gymos)
- domain/  lógica pura: modelos, 1RM, récords, progresión, discos, catálogo, plantillas, asistente, copias
- data/    SQLite (tabla records), estado observable y PDF
- rest/    alarma y notificaciones del descanso
- reminder/ recordatorios semanales de entrenamiento
- ui/      tema, componentes y pantallas

## Traer los datos de la versión web
En la web: Perfil > Copias de seguridad > JSON. En la app: Perfil > Importar copia JSON.

## Decisiones
- SQLiteOpenHelper en lugar de Room: sin KSP y con el mismo formato de registro que la web.
- Los récords no se guardan; se calculan desde las series.
- El calentamiento no cuenta para volumen, series ni récords.

## Pendiente
Imágenes de ejercicios,
sincronización entre dispositivos (Supabase) y asistente con IA.

## Idiomas
Español e inglés (Perfil > Idioma). Los textos van en el código con tx("es", "en"); no usa strings.xml.

## Dibujos de ejercicios
54 ejercicios tienen dibujo (app/src/main/assets/exercises). Son de Greg Priday (Everkinetic), CC BY-SA 4.0; ver ATTRIBUTION.md en esa carpeta. El resto no tiene imagen.

## Diseño
- Barra inferior: Inicio, Entreno, Progreso, Ejercicios, Perfil.
- Entreno: un ejercicio cada vez (miniaturas arriba), serie actual con fila de objetivo ◎, columna 10RM, sesión anterior debajo y botón de temporizador.
- Colores (en `ui/App.kt`): azul para acciones, verde para series hechas, ámbar para récords y rojo para borrar.
- Componentes comunes en `ui/Design.kt`: panel inferior, lista arrastrable, miniaturas y filas de navegación.

## Catálogo de ejercicios

1.000 ejercicios importados desde la hoja de cálculo (`app/src/main/resources/catalog.tsv`), unidos con los anteriores (1.021 en total). La forma de carga y de medición se deduce del nombre y el equipamiento.

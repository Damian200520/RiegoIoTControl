# RiegoIoTControl

Prototipo Android nativo desarrollado en **Kotlin** para el caso universitario **Controlador IoT de Riego a Distancia** de la asignatura **INFO8: Computacion Web y Movil**.

La app simula el envio de pulsos logicos a un servidor de riego, considerando **latencia**, **confirmacion asincrona**, **errores aleatorios**, **timeout** y **estado remoto** del sistema.

## Objetivo

Demostrar una solucion movil clara, funcional y defendible para un escenario IoT donde la interfaz debe reflejar en tiempo real el estado de una operacion remota que no responde de forma inmediata.

## Caracteristicas principales

- Interfaz nativa con **Jetpack Compose**
- Arquitectura **MVVM**
- Estado reactivo con **StateFlow**
- Logica asincrona con **corrutinas**
- Capa de datos con **Repository**
- API simulada interna con **FakeIrrigationApi**
- Persistencia basica con **DataStore**
- Historial local de comandos
- Reintento de ultimo comando en caso de error o timeout
- Navegacion simple con secciones de `Control`, `Actividad` y `Acerca de`

## Estados manejados

- `Apagado`
- `Enviando pulso`
- `Esperando confirmacion`
- `Riego activo`
- `Riego detenido`
- `Error de servidor`
- `Timeout`

## Arquitectura

Diagrama del prototipo:

```text
Usuario -> UI Jetpack Compose -> ViewModel -> Repository -> FakeIrrigationApi
        -> Confirmacion asincrona -> StateFlow -> UI actualizada
```

Arquitectura cloud-first propuesta para una version real:

```text
App movil Android -> API REST/HTTPS -> Backend cloud -> Controlador IoT real -> Electrovalvula
```

En este repositorio, el backend y el dispositivo IoT son simulados para demostrar la logica de negocio y el comportamiento asincrono en la interfaz.

## Stack tecnologico

- **Kotlin**
- **Android Studio**
- **Jetpack Compose**
- **Material 3**
- **ViewModel**
- **StateFlow**
- **Kotlin Coroutines**
- **DataStore Preferences**

## Estructura principal

```text
app/src/main/java/com/example/controladoriotderiegoadistancia/
|- MainActivity.kt
|- IrrigationViewModel.kt
|- IrrigationRepository.kt
|- FakeIrrigationApi.kt
|- IrrigationPreferences.kt
|- IrrigationUiState.kt
|- IrrigationCommand.kt
|- CommandLog.kt
```

## Flujo funcional

1. El usuario selecciona una duracion.
2. Presiona `Activar` o `Detener`.
3. La UI envia la accion al `ViewModel`.
4. El `ViewModel` actualiza el estado a `Enviando pulso` y luego `Esperando confirmacion`.
5. El `Repository` delega en `FakeIrrigationApi`.
6. La API simulada responde con exito, error o timeout.
7. El `StateFlow` actualiza la interfaz automaticamente.
8. El comando queda registrado en el historial.

## Simulacion implementada

- Latencia aleatoria entre **1 y 5 segundos** en escenarios normales
- Posibilidad de **error aleatorio**
- Posibilidad de **timeout** si el servidor tarda demasiado
- Persistencia del ultimo estado e historial corto
- Reintento del ultimo comando fallido

## Seguridad y buenas practicas

- Se simula un token en la capa de datos solo con fines academicos.
- En produccion no se debe hardcodear una API key en la app.
- Una implementacion real deberia usar:
  - `HTTPS`
  - autenticacion y autorizacion
  - validacion de comandos en backend
  - confirmacion real del dispositivo IoT
- La app no requiere permisos invasivos.
- Se aprovecha el modelo de **sandboxing** de Android.

## Rendimiento y optimizacion movil

- UI ligera para dispositivos Android de gama media
- Bajo consumo de RAM
- Sin operaciones pesadas de CPU o GPU
- Corrutinas para no bloquear el `Main Thread`
- Estructura simple que reduce riesgo de `OOM Killer`
- Carga moderada que evita `Thermal Throttling`

## Ejecucion del proyecto

### Requisitos

- Android Studio
- SDK de Android configurado
- Emulador Android o dispositivo fisico

### Pasos

1. Clonar el repositorio:

```bash
git clone https://github.com/Damian200520/RiegoIoTControl.git
```

2. Abrir el proyecto en Android Studio.
3. Esperar el `Gradle Sync`.
4. Ejecutar en un emulador o dispositivo.

Tambien puedes compilar por terminal con el JDK embebido de Android Studio si es necesario.

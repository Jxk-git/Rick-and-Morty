# Rick and Morty Explorer

Aplicación Android nativa en Kotlin y Jetpack Compose para explorar personajes de la API pública de [Rick and Morty](https://rickandmortyapi.com/).

## Requisitos

- Android Studio reciente con soporte para Android Gradle Plugin 9.5.
- JDK 17.
- Android SDK 37.
- Emulador o dispositivo con Android 7.0 (API 24) o superior.
- Conexión a Internet para consultar personajes y episodios.

## Ejecutar

1. Abre la carpeta raíz del proyecto en Android Studio.
2. Espera a que Gradle sincronice las dependencias.
3. Selecciona el módulo `:app` y un emulador o dispositivo.
4. Ejecuta la configuración `app`.

También puedes compilar desde la raíz con `./gradlew :app:assembleDebug`.

## Funcionalidades

- Registro e inicio de sesión local almacenados con Room. Las contraseñas se protegen con PBKDF2-HMAC-SHA256 y una sal aleatoria por usuario.
- Listado de personajes con búsqueda, filtros de estado y especie, paginación y pull to refresh.
- Pantalla de detalle con ubicación, origen, género y episodios.
- Favoritos y episodios vistos guardados por usuario en Room.
- Acceso a favoritos protegido mediante autenticación biométrica del dispositivo.

## Arquitectura

La interfaz Compose consume un `AppViewModel`; este coordina una capa de datos local Room y un cliente de API remoto. El código se divide en `data` y presentación para mantener responsabilidades separadas y facilitar su evolución.

## Publicar en GitHub

Crea un repositorio vacío en tu cuenta de GitHub y, desde la raíz del proyecto, guarda los cambios y publica la rama actual:

```bash
git add .
git commit -m "Build Rick and Morty explorer"
git remote add origin https://github.com/<usuario>/<repositorio>.git
git push -u origin HEAD
```

No se incluyeron credenciales ni un remoto específico porque dependen de la cuenta de GitHub del desarrollador.

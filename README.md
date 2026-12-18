# SwitchJS Emulator & OS

Aplicación web con interfaz estilo Nintendo Switch, hecha con React, TypeScript, Vite y Tailwind CSS. Incluye Home, Ajustes, Álbum, eShop/ROMs, mandos y giroscopio, inspector de ROM y varios juegos jugables (plataformas, carreras, puzzle, pelea, aventura y CHIP-8).

El inspector analiza cabeceras y metadatos de archivos NRO/NSP/XCI. No incluye ROMs, claves ni binarios comerciales.

## Requisitos

- Node.js
- npm

## Uso

```bash
npm install      # instalar dependencias
npm run dev      # servidor de desarrollo con Vite
npm run build    # compilar la web a dist/ y el servidor a server.js
npm start        # servir dist/ en localhost (por defecto puerto 3000)
npm run lint     # comprobar tipos con TypeScript
npm run clean    # borrar dist/ y server.js
```

El puerto se puede cambiar con `PORT=4000 npm run dev` o `PORT=4000 npm start`. El servidor escucha solo en `127.0.0.1`.

## Exportación Android

`GET /api/export-android` devuelve un ZIP con una lista blanca de archivos del proyecto Android (`app/`, `switchui/`, `switchui-demo/` y archivos base de Gradle). Excluye documentación interna, parches, scripts, builds y archivos sensibles.

## Estructura

- `src/`: interfaz y lógica de la app web.
- `server.ts` y `serverZip.ts`: servidor local y generador del ZIP de Android.
- `public/`: recursos estáticos.
- `android/`: app Android nativa (Kotlin + Jetpack Compose + C++17 NDK), biblioteca SwitchUI, demo, parches y scripts de compilación.
- `tests/fixtures/`: documentación de fixtures locales de prueba.
- `vendor/eden/`: checkout del emulador Eden en un repositorio separado; no se versiona en este repo.

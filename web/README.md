# English Class — frontend

Interfaz en español para la profesora y un portal simple para el alumno.

## Cómo correrlo

```sh
cd web
cp .env.example .env.local
npm install
npm run dev
```

El servidor de desarrollo queda en `http://127.0.0.1:43147`.

`NEXT_PUBLIC_API_URL` apunta a la API. Si no se define, se usa `https://api-production-0475e4e4.up.railway.app`.

En esta primera versión el navegador llama a `/api/v1` del propio Next y el servidor reenvía a esa URL. Así el login funciona aunque la API publicada todavía solo acepte el origen `http://localhost:5173`. Para hablarle directo a la API desde el navegador, `NEXT_PUBLIC_API_DIRECT=true` y el origen del frontend tiene que estar en `APP_CORS_ALLOWED_ORIGINS`.

La renovación de sesión usa la cookie `ec_refresh`. Esa cookie hoy es `SameSite=Lax`, así que un frontend en otro sitio (por ejemplo Vercel) no la va a mandar a Railway. El access token dura unos 10 minutos y alcanza para entrar. Cuando el frontend viva en otro origen, la API va a necesitar el origen en CORS y, si no hay proxy, `SameSite=None` con cookie `Secure`.

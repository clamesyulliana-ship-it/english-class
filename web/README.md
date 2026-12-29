# English Class — frontend

Teacher dashboard and a simple student portal. The default language is English. Spanish can be selected with the English / Español switch, and the choice is kept in the browser.

## Run it

```sh
cd web
cp .env.example .env.local
npm install
npm run dev
```

The development server is at `http://127.0.0.1:43147`.

`NEXT_PUBLIC_API_URL` points at the API. If it is not set, the app uses `https://api-production-0475e4e4.up.railway.app`.

In this first version the browser calls `/api/v1` on Next, and the server forwards the request to that URL. Login works even though the published API still allows only the origin `http://localhost:5173`. To call the API directly from the browser, set `NEXT_PUBLIC_API_DIRECT=true` and make sure the frontend origin is listed in `APP_CORS_ALLOWED_ORIGINS`.

Session refresh uses the `ec_refresh` cookie. That cookie is still `SameSite=Lax`, so a frontend on another site (for example Vercel) will not send it to Railway. The access token lasts about 10 minutes and is enough to sign in. When the frontend lives on another origin, the API will need that origin in CORS and, without the proxy, `SameSite=None` with a `Secure` cookie.

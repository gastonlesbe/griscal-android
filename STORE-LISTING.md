# Griscal — Play Store listing (ASO rewrite 2026-11-30)

Based on the Day-1 competitor teardown (`agents/memory/competitor-reports/app-teardowns/2026-11-30-griscal.md`).
Problem: old title "Griscal: Hogar y Familia" has **zero search keywords**; 5+ installs, 0 reviews. Competitors (11pets,
Arch-Pet) put money keywords in the title/subtitle. Below is ready to paste into Play Console → Store presence.

> Play limits: **Title ≤ 30 chars · Short description ≤ 80 chars · Full description ≤ 4000 chars.**

## Title (≤30) — pick one (recommended first)
- **`Griscal: Mascotas y Familia`**  (27) ← recommended: adds the high-search word "Mascotas", keeps breadth.
- `Griscal: Mascotas, Casa y Auto` (30) ← if we want the all-in-one angle up front.
- `Griscal: Vacunas y Recordatorios` (32 — too long, trim to) `Griscal: Vacunas y Turnos` (25).

## Short description (≤80) — the 80 chars that drive search + the install tap
`Vacunas, remedios, turnos y vencimientos de tus mascotas, familia, casa y auto.`  (79)

## Full description (≤4000)
```
🏡 Griscal — Una sola app para los recordatorios de tu casa: mascotas, familia, auto y hogar.

Vacunas de tu perro, los remedios de tu familia, el turno del médico, la VTV y el service del auto,
los vencimientos de la casa… hoy está todo en tu cabeza (o en cinco apps distintas). Griscal lo junta
en un solo lugar y te avisa al celular ANTES de que se pase.

Simple, sin vueltas, y gratis para empezar.

✨ TODO LO QUE PODÉS ORGANIZAR

🐾 Mascotas
Una ficha por mascota con vacunas, antiparasitarios, peso, turnos del veterinario y medicamentos.
Recibí un aviso antes de cada vencimiento. Mostrále la ficha al vet y listo.

💊 Medicamentos de la familia
Cargá los remedios de cada persona o mascota, con dosis y horario. Recordatorios que se repiten solos,
para que nada se olvide ni se duplique.

📅 Turnos y vencimientos
Médico, dentista, cumpleaños, renovaciones, impuestos. Lo cargás una vez y Griscal te lo recuerda.

🚗 Auto y hogar
VTV, service, seguro, patente, el mantenimiento de la casa. Cargá la fecha y te avisa antes, al celu
y al mail. Sumá "Agendar en Google Calendar" con un toque.

👨‍👩‍👧 Compartido con tu familia
Compartí las fichas en tiempo real: todos ven qué se hizo y qué falta. Ideal si cuidás a alguien.

💰 Gastos
Mirá cuánto se va en salud, mascotas, auto y casa, mes a mes.

✅ POR QUÉ GRISCAL
• Una app en lugar de cinco — mascotas, familia, auto y hogar juntos
• Avisos automáticos antes de cada dosis, turno o vencimiento
• Simple de verdad: lo cargás en un minuto, sin manual
• Compartí con tu familia en tiempo real
• También en el navegador: entrá en griscal.app desde cualquier dispositivo
• Gratis para empezar (1 mascota). Sin anuncios.

✅ PARA QUIÉN ES
• Dueños de mascotas que no quieren olvidarse una vacuna o la pipeta
• Familias que manejan turnos y remedios de varias personas
• Quien cuida a un familiar y necesita recordatorios de medicación
• Cualquiera que quiera la VTV, el service y los vencimientos de la casa en un solo lugar

Descargá Griscal gratis y sacate de la cabeza todo lo que hay que recordar en casa.
Mascotas, familia, auto y hogar. Un aviso al celu antes de que se pase.
```

### Notes on the copy
- Keyword front-loading: **mascotas, vacunas, recordatorios, medicamentos, turnos, vencimientos, VTV, service** — the
  phrases people actually search, which the old listing lacked.
- Weaponises competitors' wounds (11pets reviews: "complicada", "paywall caro"): we lead with **"simple, sin vueltas"**
  and **"gratis para empezar (1 mascota)"**.
- ⚠️ **Honesty guard:** says "gratis para empezar (1 mascota)" / "sin anuncios" — NOT "sin suscripciones" (the web app
  has paid plans; the old listing's "sin publicidad, sin suscripciones" would become the same complaint as 11pets).

## Screenshots & feature graphic (TO PRODUCE — design pass)
Current screenshots = raw dark app forms, first one is a notification → low conversion. Replace with 6 designed,
captioned screens (light or teal-branded background + one headline each), leading with the value, not a form:
1. "Todo lo de casa en una app" (hero montage)
2. "Vacunas y turnos de tus mascotas"
3. "Los remedios de la familia, a horario"
4. "VTV, service y seguro del auto"
5. "Te avisa al celu antes de que se pase"
6. "Compartido con tu familia"
Plus a **feature graphic 1024×500** with the all-in-one promise + teal brand + the "G".
→ Can be produced like the video assets (Remotion/HTML render). Pending Gaston's go-ahead.

## Ships with
- In-app Play review prompt (code, this release): `WebAppActivity.maybeAskForReview()` — asks after 3rd real session,
  once, to seed ratings (we had 0). Dependency `com.google.android.play:review:2.0.2`. versionCode 6→7 / 1.5→1.6.
```

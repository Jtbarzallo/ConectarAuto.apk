# Lista de mejoras — Conectar Auto JAT

## Hecho
- [x] v1.0 (2026-11-28): pedido de Jorge: "Crea una aplicación para que se conecte rápidamente con el celular,
      he estado teniendo problemas con Android Auto; la aplicación que utiliza se llama Zlink".
      Problema: la radio del Versa (Zlink, inalámbrico) no conecta sola; hoy lo arregla reiniciando la radio.
      Botón grande CONECTAR: 1) prende WiFi, 2) apaga y prende Bluetooth, 3) pide a la radio conectarse
      (audio y llamadas), 4) espera hasta 30 s con 3 intentos. Muestra cada paso en letra grande.
      Elegir la radio de la lista de equipos emparejados. Estado CONECTADA / No conectada.
      Botón en el panel rápido ("Conectar radio"): un toque y conecta sin abrir la app.
      Modo automático (opcional): busca la radio cada 30 s y se conecta sola; vuelve al prender el teléfono.
      Historial de los últimos intentos. Letra grande y en negrita.

## Pendiente / ideas
- [ ] Si conecta el Bluetooth pero Android Auto no arranca en la radio, abrir/reiniciar Android Auto en el celular.
- [ ] Modo automático solo cuando el celular se conecta al cargador del carro.
- [ ] Avisar con sonido cuando quede conectado.

## Bitácora
- 2026-11-28: Creación de la app. Mismo esquema que Carga JAT (Kotlin, sin librerías, compila en GitHub Actions,
  misma firma jat.keystore). targetSdk 28 a propósito: es lo que deja a la app apagar/prender Bluetooth y WiFi
  y pedir la conexión a la radio (Android 13+ no lo permite a apps nuevas). Android puede avisar
  "app para una versión antigua": es normal, se instala igual.
  Respaldo (regla JAT): radio elegida, opciones e historial en Descargas/ConectarAutoJAT/respaldo_conectar_auto.json;
  al reinstalar se recupera solo (al dar el permiso de archivos).
- [x] 2026-11-30: pedido de Jorge: firma de autor **JanOceans** (olas verdes, "Jan" en verde) con "JAT – Jorge Andrés Toledo · Cuenca, Ecuador · mes y año de desarrollo" al pie de la pantalla. Fija abajo en la pantalla principal (Nov 2026).
- [x] 2026-11-30: pedido de Jorge: la firma JanOceans va dentro de una tarjeta blanca (letra oscura, "Jan" en verde), también en las apps de fondo oscuro.
- [x] 2027-01-01: ⬇ botón «Buscar actualización» con porcentaje de descarga. Pedido de Jorge

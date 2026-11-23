# Reto 11 — Chef IA 🍳

**Integración con Inteligencia Artificial Generativa**
Desarrollo de Aplicaciones para Dispositivos Móviles — Universidad Nacional de Colombia

---

## 📱 Descripción

**Chef IA** es una aplicación Android que se integra con un modelo de **inteligencia artificial generativa** (Google **Gemini**) para ofrecer un **chatbot asistente de cocina**.

El usuario conversa con el asistente en lenguaje natural: puede indicar los ingredientes que tiene, pedir recetas, sustituciones, tiempos de cocción, técnicas o consejos de conservación, y el asistente responde de forma clara y organizada (lista de ingredientes + pasos numerados).

El reto permite elegir entre un chatbot, generación de texto o generación de imágenes. Aquí se implementó un **chatbot especializado en cocina**.

---

## 🎯 Objetivos

- Construir una app Android que consuma un modelo de IA generativa en la nube.
- Implementar un chatbot con un propósito específico (asistente de cocina) mediante una instrucción de sistema.
- Mantener **memoria de la conversación** (el modelo recibe el historial completo).
- Ofrecer una interfaz agradable con temática culinaria.
- Manejar correctamente el trabajo de red fuera del hilo principal y los posibles errores.

---

## ✨ Funcionalidades

- 💬 **Chat conversacional** con burbujas de usuario y asistente.
- 🧠 **Memoria de conversación**: el asistente recuerda los mensajes anteriores del hilo.
- 🍳 **Especialización en cocina** mediante una instrucción de sistema (`system_instruction`).
- 🏠 **Lobby de bienvenida** que explica dónde está el usuario, qué puede hacer y cómo empezar, con **sugerencias** tocables para iniciar la conversación.
- ⏳ **Indicador de "escribiendo…"** mientras se espera la respuesta del modelo.
- 🔄 **Conservación del estado** al rotar la pantalla (`onSaveInstanceState`).
- ⚠️ **Manejo de errores** claro (sin conexión, clave inválida, límite de uso, etc.).
- 🎨 **Diseño culinario** con paleta cálida (tomate, azafrán y crema).

> La conversación **no se persiste** entre ejecuciones (por diseño del reto): al cerrar y abrir la app vuelve a mostrarse el chat de ejemplo.

---

## 🧠 Arquitectura y componentes

La app separa la lógica de datos (capa `data`) de la interfaz (`ui` y `MainActivity`), siguiendo el estilo del Reto 10.

### `MainActivity`
Controla la interfaz: campo de texto, botón de envío, lista de mensajes, indicador de "escribiendo…", carga de la conversación de ejemplo, envío de mensajes y restauración del estado.

### `data/GeminiClient`
Cliente del modelo **Gemini**. Antes de generar, **descubre automáticamente** qué modelo de texto tiene disponible tu clave (consulta `ListModels` y elige uno de tipo *flash*), evitando el error `404` por nombres de modelo obsoletos. Luego realiza una petición `POST` al endpoint REST `generateContent` con:
- La **instrucción de sistema** que define el rol de asistente de cocina.
- El **historial completo** de la conversación (roles `user` / `model`), que da la memoria.

Sigue el patrón de red del Reto 10: el trabajo corre en un `ExecutorService` de un solo hilo y el resultado se entrega mediante un `Callback`; `MainActivity` publica las actualizaciones en el hilo principal con un `Handler`. El parseo del JSON se hace con `org.json` del SDK de Android (sin librerías externas).

### `data/ChatMessage`
Modelo de un mensaje: rol (`USUARIO` / `ASISTENTE`) y texto.

### `ui/ChatAdapter`
Adaptador del `RecyclerView` con tres tipos de vista: mensaje de usuario (burbuja a la derecha), mensaje del asistente (burbuja a la izquierda con avatar de chef) e indicador de "escribiendo…".

---

## 🔑 Configuración de la clave de Gemini (importante)

La app necesita una clave de la API de Google Gemini. **La clave no se incluye en el código ni se sube a git**: se lee desde `local.properties` y se expone mediante `BuildConfig`.

1. Consigue una clave **gratuita** en 👉 https://aistudio.google.com/apikey
2. Abre el archivo `local.properties` en la raíz del proyecto (ya está en `.gitignore`).
3. Agrega o edita la línea con tu clave real:

   ```properties
   GEMINI_API_KEY=TU_CLAVE_REAL_AQUI
   ```

4. Sincroniza Gradle y ejecuta la app.

> Si la clave no está configurada, la app compila y abre igual, pero al enviar un mensaje mostrará un aviso indicando que falta la clave.

---

## ▶️ Ejecución del proyecto

1. Abrir el proyecto **Reto 11** en Android Studio.
2. Configurar la clave de Gemini en `local.properties` (ver sección anterior).
3. Sincronizar Gradle.
4. Ejecutar en un dispositivo o emulador con conexión a Internet.

Compilación por línea de comandos:

```bash
./gradlew assembleDebug
```

Resultado esperado:

```text
BUILD SUCCESSFUL
```

---

## 🛠️ Tecnologías utilizadas

- **Java**
- **Android** / **Android Studio** / **Gradle (Kotlin DSL)**
- **Google Gemini** (API REST `generateContent`, con selección automática del modelo disponible)
- `HttpURLConnection` + `ExecutorService` + `Handler` para la red
- `org.json` para el parseo
- `RecyclerView`, `Material3`, `ConstraintLayout`
- `BuildConfig` para la gestión de la clave

---

## 🔒 Seguridad

- La clave de la API vive solo en `local.properties` (ignorado por git) y se expone únicamente a través de `BuildConfig.GEMINI_API_KEY`.
- La clave se envía a Gemini en la cabecera `x-goog-api-key`, no en la URL.
- Permiso `INTERNET` declarado en el manifest para el consumo del servicio.

---

## 👨‍💻 Autor

**Guillermo Moya Romero**
Universidad Nacional de Colombia — Facultad de Ingeniería
Curso: Desarrollo de Aplicaciones para Dispositivos Móviles

---

## 📄 Licencia

Proyecto académico desarrollado para el curso **Desarrollo de Aplicaciones para Dispositivos Móviles**.

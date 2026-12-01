# Reto 12 — Chef IA con Login 🍳🔐

**Delegando la Autenticación**
Desarrollo de Aplicaciones para Dispositivos Móviles — Universidad Nacional de Colombia

---

## 📱 Descripción

Este reto parte de la app **Chef IA** (Reto 11) —un chatbot asistente de cocina con Google Gemini— y le añade **autenticación delegada**: antes de entrar a la cocina, la persona inicia sesión con su cuenta de **Google** a través de **Firebase Authentication**.

La app **no almacena contraseñas**: delega todo el proceso de credenciales en Google. Al autenticarse, muestra un mensaje de **éxito** (saludando por el nombre) o de **fallo** según corresponda, y permite **cerrar sesión**.

---

## 🎯 Objetivos del reto

- Delegar la autenticación en un proveedor externo (Google vía Firebase).
- No almacenar contraseñas en la aplicación.
- Redirigir al servicio del tercero, que es quien solicita las credenciales.
- Mostrar un mensaje claro de autenticación exitosa o fallida.

---

## ✨ Funcionalidades

- 🔐 **Pantalla de login** con botón "Continuar con Google" y temática culinaria.
- 🙋 **Mensaje de éxito/fallo** tras el intento de autenticación.
- 🚪 **Entrada al chat** solo tras autenticarse (sesión persistente: si ya iniciaste sesión, entra directo).
- 👋 **Saludo personalizado**: el chat saluda por el primer nombre de la cuenta.
- 🔁 **Cerrar sesión** desde el chat, que regresa a la pantalla de login.
- 🍳 Todo lo del Reto 11: chatbot de cocina con Gemini, Markdown, lobby, etc.

---

## 🧠 Cómo funciona la autenticación

El flujo delega las credenciales en Google (la app nunca las ve):

1. La persona toca **Continuar con Google**.
2. **Credential Manager** muestra la hoja de cuentas de Google del dispositivo (el tercero pide las credenciales).
3. Google devuelve un **ID token** firmado.
4. Ese token se cambia por una credencial de **Firebase** (`GoogleAuthProvider`) y se inicia sesión con `FirebaseAuth.signInWithCredential`.
5. Según el resultado, se muestra éxito o fallo.

### Componentes principales

- **`auth/AuthManager`** — orquesta el login con Google + Firebase, el estado de sesión y el cierre de sesión.
- **`auth/UsuarioAutenticado`** — datos públicos del usuario (nombre, correo, foto). Sin contraseñas.
- **`LoginActivity`** — pantalla de inicio de sesión (punto de entrada de la app).
- **`MainActivity`** — el chat de Chef IA; tiene guardia de sesión y botón de cerrar sesión.

---

## 🔧 Configuración necesaria (IMPORTANTE)

La app se compila sin configuración, pero para que el **login funcione de verdad** debes hacer unos pasos en la consola de Firebase, usando el proyecto que ya tienes del triqui online (**`triqui-online-c3233`**). Nada de esto queda en git.

### Paso 1 — Obtener tu huella SHA-1

El login con Google exige registrar la huella del certificado con el que firmas la app en depuración. Desde la carpeta `Reto 12`, ejecuta:

```powershell
.\gradlew.bat signingReport
```

Copia el valor **SHA1** que aparece bajo la variante `debug` (algo como `AB:CD:12:...`).

### Paso 2 — Registrar la app en Firebase

1. Entra a la [consola de Firebase](https://console.firebase.google.com/) y abre el proyecto **triqui-online-c3233**.
2. **Configuración del proyecto → Tus apps → Agregar app → Android.**
3. En **nombre del paquete** escribe exactamente:
   ```
   co.edu.unal.reto11_chef
   ```
4. En **huella SHA-1** pega la SHA1 del Paso 1. *(Este paso es obligatorio para Google Sign-In.)*
5. Registra la app.

### Paso 3 — Habilitar Google como proveedor

1. En Firebase, ve a **Authentication → Sign-in method** (Método de acceso).
2. Habilita **Google** como proveedor y guarda.

### Paso 4 — Descargar `google-services.json`

1. En **Configuración del proyecto → Tus apps**, descarga el archivo **`google-services.json`** de la app que registraste.
2. Reemplaza con él el archivo **placeholder** que está en:
   ```
   Reto 12/app/google-services.json
   ```
   (El placeholder solo sirve para que el proyecto compile; debe sustituirse por el real.)

### Paso 5 — Configurar el Web Client ID

El login necesita el **Web Client ID** (cliente OAuth de tipo *Web*) de tu proyecto:

1. Lo encuentras en el `google-services.json` descargado (busca el `client_id` cuyo `client_type` es 3) o en **Google Cloud → APIs y servicios → Credenciales → ID de cliente de OAuth 2.0 → Web client**.
2. Ábrelo y cópialo (termina en `.apps.googleusercontent.com`).
3. En el archivo `Reto 12/local.properties` (no se sube a git) pon:
   ```properties
   DEFAULT_WEB_CLIENT_ID=TU_WEB_CLIENT_ID.apps.googleusercontent.com
   ```

### Paso 6 — (Ya configurado) Clave de Gemini

Como esta app también usa el chat, mantén tu clave de Gemini en `local.properties`:
```properties
GEMINI_API_KEY=TU_CLAVE_DE_GEMINI
```

---

## ▶️ Ejecución

1. Abrir el proyecto **Reto 12** en Android Studio.
2. Completar los pasos de configuración de Firebase (arriba).
3. Sincronizar Gradle y ejecutar en un dispositivo/emulador con internet.

Compilación por línea de comandos:

```powershell
.\gradlew.bat assembleDebug
```

---

## 🛠️ Tecnologías utilizadas

- **Java**, **Android**, **Gradle (Kotlin DSL)**
- **Firebase Authentication** (BoM) para la autenticación delegada
- **Credential Manager** + **Google Identity Services** (`googleid`) para el inicio de sesión con Google
- **Google Gemini** (chat del Reto 11)
- `RecyclerView`, `Material3`, `ConstraintLayout`
- `BuildConfig` para gestionar claves fuera del control de versiones

---

## 🔒 Seguridad

- La app **no almacena contraseñas**: la autenticación la realiza Google.
- El `Web Client ID` y la clave de Gemini viven en `local.properties` (ignorado por git), expuestos vía `BuildConfig`.
- El `google-services.json` real no debe subirse si se quiere mantener privado el proyecto; aquí se incluye por tratarse de un entregable académico (revisar antes de publicar).

---

## 👨‍💻 Autor

**Guillermo Moya Romero**
Universidad Nacional de Colombia — Facultad de Ingeniería
Curso: Desarrollo de Aplicaciones para Dispositivos Móviles

---

## 📄 Licencia

Proyecto académico desarrollado para el curso **Desarrollo de Aplicaciones para Dispositivos Móviles**.

/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** URL del backend en producción, por ejemplo https://agenda-backend.onrender.com */
  readonly VITE_API_URL?: string
  /** 'true' muestra el usuario demo en el login (demo pública del portafolio) */
  readonly VITE_MODO_DEMO?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}

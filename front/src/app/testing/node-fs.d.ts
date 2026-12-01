// Declaración mínima de lo único que los tests usan de Node (no hay @types/node en el proyecto).
declare module 'node:fs' {
  export function readFileSync(ruta: string, codificacion: 'utf8'): string;
}

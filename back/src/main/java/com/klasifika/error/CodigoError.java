package com.klasifika.error;

/** Códigos de error que el servidor devuelve al cliente (el front los traduce al gallego). */
public final class CodigoError {

    public static final String CREDENCIALES_INVALIDAS = "CREDENCIALES_INVALIDAS";
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    public static final String NO_AUTORIZADO = "NO_AUTORIZADO";
    public static final String COMPETICION_NO_ENCONTRADA = "COMPETICION_NO_ENCONTRADA";
    public static final String NOMBRE_COMPETICION_VACIO = "NOMBRE_COMPETICION_VACIO";
    public static final String NOMBRE_COMPETICION_DEMASIADO_LARGO = "NOMBRE_COMPETICION_DEMASIADO_LARGO";
    public static final String COMPETICION_DUPLICADA = "COMPETICION_DUPLICADA";
    public static final String FECHA_EVENTO_INVALIDA = "FECHA_EVENTO_INVALIDA";
    public static final String MODALIDAD_INVALIDA = "MODALIDAD_INVALIDA";
    public static final String NOMBRE_CATEGORIA_VACIO = "NOMBRE_CATEGORIA_VACIO";
    public static final String NOMBRE_CATEGORIA_DEMASIADO_LARGO = "NOMBRE_CATEGORIA_DEMASIADO_LARGO";
    public static final String CATEGORIA_DUPLICADA = "CATEGORIA_DUPLICADA";
    public static final String CATEGORIA_NO_ENCONTRADA = "CATEGORIA_NO_ENCONTRADA";
    public static final String CONFIGURACION_BLOQUEADA = "CONFIGURACION_BLOQUEADA";
    public static final String TRANSICION_NO_PERMITIDA = "TRANSICION_NO_PERMITIDA";
    public static final String SIN_CATEGORIAS = "SIN_CATEGORIAS";
    public static final String SIN_PRUEBAS = "SIN_PRUEBAS";
    public static final String PUNTOS_A_CERO_BLOQUE = "PUNTOS_A_CERO_BLOQUE";
    public static final String PUNTOS_A_CERO_VIA = "PUNTOS_A_CERO_VIA";
    public static final String NUMERO_PRUEBAS_INVALIDO = "NUMERO_PRUEBAS_INVALIDO";
    public static final String NUMERO_PRUEBAS_EXCEDE_MAXIMO = "NUMERO_PRUEBAS_EXCEDE_MAXIMO";
    public static final String PUNTOS_INVALIDOS = "PUNTOS_INVALIDOS";
    public static final String NIVEL_PUNTUACION_DESCONOCIDO = "NIVEL_PUNTUACION_DESCONOCIDO";
    // Inscripción (spec 002)
    public static final String NOMBRE_EQUIPO_VACIO = "NOMBRE_EQUIPO_VACIO";
    public static final String NOMBRE_EQUIPO_DEMASIADO_LARGO = "NOMBRE_EQUIPO_DEMASIADO_LARGO";
    public static final String EQUIPO_DUPLICADO = "EQUIPO_DUPLICADO";
    public static final String EQUIPO_NO_ENCONTRADO = "EQUIPO_NO_ENCONTRADO";
    public static final String PARTICIPANTE_NO_ENCONTRADO = "PARTICIPANTE_NO_ENCONTRADO";
    public static final String INSCRIPCION_CERRADA = "INSCRIPCION_CERRADA";
    public static final String CATEGORIA_CON_EQUIPOS = "CATEGORIA_CON_EQUIPOS";
    public static final String MODALIDAD_CON_EQUIPOS = "MODALIDAD_CON_EQUIPOS";
    public static final String CODIGO_NO_VALIDO = "CODIGO_NO_VALIDO";
    public static final String DEMASIADOS_INTENTOS_CODIGO = "DEMASIADOS_INTENTOS_CODIGO";
    public static final String ENTRADA_CERRADA = "ENTRADA_CERRADA";
    public static final String NOMBRE_PARTICIPANTE_VACIO = "NOMBRE_PARTICIPANTE_VACIO";
    public static final String NOMBRE_PARTICIPANTE_DEMASIADO_LARGO = "NOMBRE_PARTICIPANTE_DEMASIADO_LARGO";
    public static final String NOMBRE_PARTICIPANTE_DUPLICADO = "NOMBRE_PARTICIPANTE_DUPLICADO";
    public static final String EQUIPO_COMPLETO = "EQUIPO_COMPLETO";
    public static final String TALLA_INVALIDA = "TALLA_INVALIDA";
    public static final String PIN_INVALIDO = "PIN_INVALIDO";
    public static final String PIN_DEMASIADO_FACIL = "PIN_DEMASIADO_FACIL";
    public static final String PIN_IGUAL_AL_TEMPORAL = "PIN_IGUAL_AL_TEMPORAL";
    public static final String PIN_INCORRECTO = "PIN_INCORRECTO";
    public static final String PIN_BLOQUEADO = "PIN_BLOQUEADO";
    public static final String PIN_BLOQUEADO_DEFINITIVO = "PIN_BLOQUEADO_DEFINITIVO";
    public static final String CAMBIO_PIN_NO_PERMITIDO = "CAMBIO_PIN_NO_PERMITIDO";
    public static final String SESION_NO_VALIDA = "SESION_NO_VALIDA";
    public static final String SESION_FINALIZADA = "SESION_FINALIZADA";
    public static final String EDICION_PARTICIPANTE_CERRADA = "EDICION_PARTICIPANTE_CERRADA";
    public static final String PETICION_INVALIDA = "PETICION_INVALIDA";
    // Ajustes de la configuración (spec 003)
    public static final String FECHA_EVENTO_PASADA = "FECHA_EVENTO_PASADA";
    public static final String COMPETICION_NO_ELIMINABLE = "COMPETICION_NO_ELIMINABLE";
    public static final String COMPETICION_NO_EN_BORRADOR = "COMPETICION_NO_EN_BORRADOR";
    public static final String COMPETICION_MODIFICADA = "COMPETICION_MODIFICADA";
    // Niveles configurables (spec 004)
    public static final String NUMERO_NIVELES_INVALIDO = "NUMERO_NIVELES_INVALIDO";
    public static final String ULTIMA_CATEGORIA = "ULTIMA_CATEGORIA";
    public static final String ACCION_NO_PERMITIDA_INDIVIDUAL = "ACCION_NO_PERMITIDA_INDIVIDUAL";
    public static final String PARTICIPANTE_PENDIENTE = "PARTICIPANTE_PENDIENTE";

    // Monitores y resultados (spec 005)
    public static final String PRUEBA_NO_ENCONTRADA = "PRUEBA_NO_ENCONTRADA";
    public static final String MONITOR_NO_ENCONTRADO = "MONITOR_NO_ENCONTRADO";
    public static final String MONITOR_CON_RESULTADOS = "MONITOR_CON_RESULTADOS";
    public static final String PRUEBA_NO_ES_VIA = "PRUEBA_NO_ES_VIA";
    public static final String USUARIO_VACIO = "USUARIO_VACIO";
    public static final String USUARIO_DEMASIADO_LARGO = "USUARIO_DEMASIADO_LARGO";
    public static final String USUARIO_DUPLICADO = "USUARIO_DUPLICADO";
    public static final String NOMBRE_MONITOR_VACIO = "NOMBRE_MONITOR_VACIO";
    public static final String NOMBRE_MONITOR_DEMASIADO_LARGO = "NOMBRE_MONITOR_DEMASIADO_LARGO";
    public static final String CONTRASENA_DEMASIADO_CORTA = "CONTRASENA_DEMASIADO_CORTA";
    public static final String CONTRASENA_DEMASIADO_LARGA = "CONTRASENA_DEMASIADO_LARGA";
    public static final String RESULTADOS_CERRADOS = "RESULTADOS_CERRADOS";
    public static final String NIVEL_NO_VALIDO = "NIVEL_NO_VALIDO";
    public static final String RESULTADO_NO_ENCONTRADO = "RESULTADO_NO_ENCONTRADO";
    public static final String VIA_NO_ASIGNADA = "VIA_NO_ASIGNADA";

    // Clasificación del participante y ocultar la clasificación (spec 010)
    public static final String COMPETICION_FINALIZADA = "COMPETICION_FINALIZADA";

    // Pantalla pública y clasificación para invitados (spec 011)
    public static final String CLASIFICACION_PUBLICA_NO_ENCONTRADA = "CLASIFICACION_PUBLICA_NO_ENCONTRADA";
    public static final String CLASIFICACION_PUBLICA_CADUCADA = "CLASIFICACION_PUBLICA_CADUCADA";
    public static final String DIRECTO_COMPLETO = "DIRECTO_COMPLETO";   // lo usa el canal público (T2)

    private CodigoError() {
    }
}

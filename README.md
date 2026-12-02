# Sistema de Control de Tareo y Faseo de Mano de Obra

![Java](https://img.shields.io/badge/Java-17%2B-orange?logo=openjdk)
![Maven](https://img.shields.io/badge/Build-Maven-blue?logo=apachemaven)
![Swing](https://img.shields.io/badge/UI-Java%20Swing-informational)
![Dependencias](https://img.shields.io/badge/dependencias%20externas-0-success)

> **Proyecto Final · Programación Orientada a Objetos**

| | |
|---|---|
| **Universidad** | _UTP - UNIVERSIDAD TECNOLOGICA DEL PERÚ_ |
| **Facultad / Escuela** | _FACULTAD DE INGENIERIA DE SISTEMAS_ |
| **Curso** | _POO - PROGRAMACIÓN ORIENTADA A OBJETOS_ |
| **Docente** | _IRANI_ |
| **Ciclo / Semestre** | _2026_ |
| **Integrantes** | _PANCCA JAHUIRA, EMMANUEL DAVID_<br>_APAZA CORNEJO, ROBERTO CARLOS_<br>|

---

## Descripción

Aplicación de escritorio en **Java 17** que automatiza el **tareo y faseo semanal de la mano de obra** en una obra de construcción.

Lee el Excel de tareo (la base de datos de horas-hombre por trabajador y día) y el Excel del **APU** (análisis de precios unitarios). Con ellos asigna a cada trabajador la **fase de obra** (concreto, encofrado, acero, movimiento de tierras, inducción, etc.) donde trabajó cada semana.

El sistema no asigna fases al azar. Para decidir se apoya en:

- el **historial** de cada trabajador en semanas anteriores;
- las **reglas de oficio**, por ejemplo que un albañil no va a movimiento de tierras;
- las **reglas obligatorias de etiqueta**: el personal en ANTAUTA siempre va en Inducción y el de turno de mina nunca;
- la **composición de cuadrilla** esperada según el APU.

Al final exporta un Excel con el faseo completo. Cada cambio queda **pintado por color** y explicado en hojas de notas y razonamiento.

Todo el programa está construido **sin librerías externas**: la lectura y escritura de archivos `.xlsx`, la interfaz gráfica y la red neuronal usan solo el JDK.

![Interfaz del sistema](docs/captura.png)

![Dashboard](docs/dashboard.png)

| Centro de control | Frentes vs APU |
|---|---|
| ![Centro de control](docs/dash-centro-control.png) | ![Frentes vs APU](docs/dash-frentes-apu.png) |
| **Personal 360°** | **Reporte A4** |
| ![Personal 360°](docs/dash-personal-360.png) | ![Reporte](docs/dash-reporte.png) |

---

## Funcionalidades

La interfaz se organiza en pestañas:

| Pestaña | Qué hace |
|---|---|
| **Red neuronal** | El motor del sistema, en tres pasos: **1 · Detectar** cuántas filas faltan o están mal, **2 · Entrenar** la red con las semanas anteriores y **3 · Predecir y fasear** esas filas. Muestra la red animada, sus métricas y la validación honesta. |
| **Dashboard** | Cinco vistas en un selector: **Resumen** (estilo presentación), **Centro de control** (tablero oscuro con tendencias, medidores, mapa de calor y decisiones por revisar), **Frentes vs APU** (semáforo de cada frente civil contra su meta y composición de cuadrillas), **Personal 360°** (buscador y línea de tiempo de 8 semanas de cada trabajador, con lo que vio la red) y **Reporte** (hoja A4 para imprimir, guardar como PDF o exportar como PNG). |
| **Asistente** | Hace un resumen automático del corte cargado (filas por fasear, anomalías, confianza) y tiene una consola para consultar por DNI, nombre o tema. |
| **Corroborar semanas** | Muestra un semáforo de reglas (OK / Falla), las HH por día, el faseo por categoría y los cambios hechos frente al archivo original. |
| **Análisis de cortes** | Revisa la integridad de cada periodo de 7 días y lo concilia con la hoja *Resumen* del Excel. |
| **Auditoría semanal** | Compara cada semana con su historial (cuadrilla, oficios, días sueltos, falsas inducciones) y propone correcciones que el usuario puede aceptar. |
| **Reglas de inducción** | Aplica las reglas obligatorias ANTAUTA / MINA. |
| **Historial, Diagnóstico, Hoja BD, Resumen** | Muestran el historial día por día, el diagnóstico por persona y APU, y vistas de la hoja original y del calendario semanal. |

Además, el sistema ofrece:

- **Dos políticas de cambio.** La *estricta* solo llena lo que falta y aplica las reglas obligatorias. La *abierta* también permite correcciones analíticas.
- **Guardado seguro.** Siempre fuerza la extensión `.xlsx`, escribe primero en un archivo temporal y verifica el libro antes de reemplazar el original.
- **Modo consola** para procesar archivos sin abrir la interfaz.

---

## Arquitectura

El código está organizado en **17 paquetes** según su responsabilidad (más de 100 clases):

```
src/main/java/tareofaseo/
├── App.java          Punto de entrada (interfaz gráfica o modo consola)
├── modelo/           Entidades del dominio: RegistroTareo, BaseDatosTareo, Catalogo…
├── excel/            Lectura y escritura de .xlsx con solo el JDK (ZIP + XML)
├── lectura/          Lectura de la BD de tareo, del Resumen y de los catálogos
├── analisis/         Análisis del tareo y del APU, perfiles históricos
├── reglas/           Reglas de oficio y de etiqueta (cadena de responsabilidad)
├── motor/            Motor de faseo: faseo con la red, respaldo por historial, metas, balance
├── ia/               Red neuronal propia: entrenamiento, métricas, predicción
├── auditoria/        Auditoría semanal y detección de inducciones falsas
├── cortes/           Análisis de cortes y verificación por semana
├── reportes/         Calendario semanal e historial diario
├── dashboard/        Modelo del dashboard: indicadores, frentes vs APU, historial del personal
├── exportacion/      Armado del Excel de salida (hojas, colores, notas, dashboard)
├── sesion/           Estado de la sesión de trabajo y guardado
├── asistente/        Asistente: resumen automático y consola de consultas
├── util/             Utilidades de fechas, números, texto y tablas
└── ui/               Interfaz Swing: ventana, paneles, tema visual
    └── dashboard/    Vistas del dashboard y sus tarjetas dibujadas con Java2D
```

El flujo principal es el siguiente:

```
Excel BD + Excel APU ──► lectura ──► analisis ──► motor (+ reglas, ia)
                                                    │
                     ui ◄── sesion ◄── auditoria / cortes / reportes
                                                    │
                                              exportacion ──► Excel faseado
```

---

## Programación Orientada a Objetos

### Principios aplicados

- **Encapsulamiento.** Cada clase oculta su estado y lo expone solo con métodos. Por ejemplo, `SesionTrabajo` centraliza el estado de la sesión y nadie lo modifica directamente.
- **Herencia.** `ModoFaseo` es la clase base de `ModoRedNeuronal` (el faseo con la red) y `ModoCompletarLogico` (el respaldo por historial cuando no hay datos para entrenar). Del mismo modo, `PanelSeccion` es la base de todas las pestañas.
- **Polimorfismo.** La interfaz ejecuta cualquier modo de faseo o regla de oficio a través de su tipo base, sin saber cuál es en concreto.
- **Abstracción.** Clases como `LibroExcel` y `HojaExcel` esconden el detalle del formato XML de los `.xlsx`.
- **Responsabilidad única.** Cada paquete y cada clase tienen una sola tarea: leer, analizar, decidir, exportar o mostrar.

### Patrones de diseño

| Patrón | Dónde |
|---|---|
| **Template Method** | `ModoFaseo`, `PanelSeccion`, `PanelModoBase`, `VistaPersonaFecha` |
| **Chain of Responsibility** | `ReglaFamilia` y sus subclases (`FamiliaObraCivil`, `FamiliaEspecialista`…) |
| **Singleton** | `ClasificadorOficios` |
| **Builder** | `ContenidoExportacion` (armado fluido de las hojas del Excel) |
| **Adapter** | `ModeloTabla` (adapta las tablas del dominio a `JTable`) |
| **Inversión de dependencias** | `RenderizadorDashboard` (interfaz del modelo) implementada por `RenderizadorSwing` (interfaz gráfica), así el Excel puede llevar las vistas como imagen sin que la exportación conozca Swing |
| **Template Method (dashboard)** | `VistaDashboard` (encabezado, grilla y exportación a imagen) y `Lamina` (tarjeta con tono claro u oscuro) |
| **Tema centralizado** | `Tema`, junto con `BotonUI` y `PestanasUI`, define el estilo visual en un solo lugar |

---

## Requisitos

- **Java 17** o superior (JDK)
- **Maven 3.8+** (NetBeans ya lo trae incluido)
- Ninguna librería externa

---

## Cómo ejecutar

### En NetBeans

1. Ve a **File → Open Project** y elige la carpeta del proyecto (la que contiene `pom.xml`).
2. Haz clic derecho sobre el proyecto y elige **Clean and Build**.
3. Haz clic en **Run** (▶).
4. En la aplicación, usa **Cargar Excel BD…** y **Cargar APU…**.

### Por consola

```bash
# Compilar y empaquetar
mvn clean package

# Abrir la interfaz gráfica
java -jar target/ControlTareoFaseo-1.0.jar

# Abrir la interfaz con los archivos ya cargados
java -jar target/ControlTareoFaseo-1.0.jar BD.xlsx APU.xlsx

# Modo consola (sin interfaz): genera el Excel faseado
java -jar target/ControlTareoFaseo-1.0.jar --cli BD.xlsx APU.xlsx SALIDA.xlsx
```

En consola, el sistema entrena la red con las semanas anteriores y fasea las filas vacías y amarillas del corte. La opción `--sin-induccion` evita aplicar las reglas de inducción.

---

## Excel de salida

El archivo exportado conserva la hoja **BD** original con el faseo aplicado y agrega estas hojas:

| Hoja | Contenido |
|---|---|
| `Resumen_Corte_*` | Resumen del corte trabajado |
| `Auditoria_Historial_DNI` | Decisión por trabajador frente a su historial |
| `Calendario_Semanal` | Calendario de la semana por persona |
| `Comparativa_Cortes` | Comparación entre cortes |
| `Razonamiento_Faseo` | Explicación de cada decisión |
| `Cobertura_Metas` / `Balance_Cuadrilla` | Comparación con las metas del APU |
| `Leyenda_Colores` | Qué significa cada color |
| `Notas_Sistema` | Notas por celda corregida o pendiente |
| `Dashboard` | Tablero nativo de Excel (se abre primero): tarjetas, frentes con semáforo, barras de datos, mapa de calor, decisiones por revisar y conclusiones |
| `Dashboard_Visual` | Las cuatro vistas del sistema como imagen, tal cual se ven en pantalla |
| `Historial_Personal` | Una fila por trabajador (HH, costo, días, saltos, decisión y confianza) y una columna por día desde la primera semana de la BD, con el faseo coloreado. Reemplaza a la antigua `Historial_Diario_Personal` |

Los colores tienen este significado:

- **Naranja:** se corrigió una regla de etiqueta.
- **Naranja claro:** hay una regla de etiqueta pendiente.
- **Amarillo:** el sistema completó o corrigió el faseo.

---

## Personalización

El nombre, el subtítulo y las iniciales del logo están en `ui/Tema.java`, en las constantes `NOMBRE_APP`, `SUBTITULO`, `INICIALES` y `NOMBRE_CORTO`. En esa misma clase está la paleta de colores.

---

## Autores

Proyecto desarrollado por _EMMANUEL DAVID , ROBERTO CARLOS_ para el curso _PROGRAMACION ORIENTADA A OBJETOS_, _UTP - UNIVERSIDAD TECNOLOGICA DEL PERU_, _2026_.

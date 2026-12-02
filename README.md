# Sistema de Control de Tareo y Faseo de Mano de Obra

![Java](https://img.shields.io/badge/Java-17%2B-orange?logo=openjdk)
![Maven](https://img.shields.io/badge/Build-Maven-blue?logo=apachemaven)
![Swing](https://img.shields.io/badge/UI-Java%20Swing-informational)
![Dependencias](https://img.shields.io/badge/dependencias%20externas-0-success)

> **Proyecto Final · Programación Orientada a Objetos**

| | |
|---|---|
| **Universidad** | _[Nombre de la universidad]_ |
| **Facultad / Escuela** | _[Facultad o escuela profesional]_ |
| **Curso** | _[Nombre del curso]_ |
| **Docente** | _[Nombre del docente]_ |
| **Ciclo / Semestre** | _[Ej. 2026-II]_ |
| **Integrantes** | _[Apellidos y nombres 1]_<br>_[Apellidos y nombres 2]_<br>_[Apellidos y nombres 3]_ |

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

```mermaid
flowchart LR
    BD[/"Excel BD"/] --> lectura
    APU[/"Excel APU"/] --> lectura
    subgraph sistema ["«sistema» Control de Tareo y Faseo"]
        lectura["«package» lectura"] --> analisis["«package» analisis"]
        analisis --> motor["«package» motor"]
        reglas["«package» reglas"] -.->|usa| motor
        ia["«package» ia<br/>Red neuronal"] -.->|usa| motor
        motor --> auditoria["«package» auditoria"]
        motor --> cortes["«package» cortes"]
        motor --> reportes["«package» reportes"]
        auditoria --> sesion["«package» sesion"]
        cortes --> sesion
        reportes --> sesion
        sesion --> ui["«package» ui"]
        sesion --> exportacion["«package» exportacion"]
    end
    exportacion --> OUT[/"Excel faseado"/]
```

### Diagrama de clases (UML)

Diagramas generados a partir del código real, con la notación UML clásica: atributos y métodos con su visibilidad (`-` privado, `#` protegido, `+` público, `~` de paquete), clases y métodos abstractos en *cursiva*, miembros estáticos subrayados, herencia con triángulo, implementación con línea punteada, composición con rombo lleno, agregación con rombo vacío y multiplicidades en los extremos.

**1 · Núcleo: modelo, sesión y exportación**

![UML núcleo](docs/uml/uml-1-nucleo.png)

**2 · Red neuronal y motor de faseo**

![UML red neuronal y motor](docs/uml/uml-2-red-y-motor.png)

**3 · Reglas de oficio**

![UML reglas](docs/uml/uml-3-reglas.png)

**4 · Dashboard y Excel**

![UML dashboard](docs/uml/uml-4-dashboard.png)

**5 · Interfaz gráfica**

![UML interfaz](docs/uml/uml-5-interfaz.png)

<details>
<summary>Vista general en Mermaid (se dibuja directamente en GitHub)</summary>

```mermaid
classDiagram
    direction TB
    class SesionTrabajo {
        -bd : BaseDatosTareo
        -red : PaqueteRed
        -resultado : ResultadoFaseo
        +cargarBaseDatos(ruta : Path) void
        +entrenarRed(epocas : int, oculta : int, maxCortes : int) PaqueteRed
        +ejecutarModo(modo : ModoFaseo, p : ParametrosFaseo) ResultadoFaseo
        +datosDashboard() DatosDashboard
        +guardarExcel(destino : Path) Path
    }
    class BaseDatosTareo {
        -registros : List~RegistroTareo~
        +delCorte(corte : LocalDate) List~RegistroTareo~
        +cortes() List~LocalDate~
    }
    class RegistroTareo {
        -dni : String
        -fecha : LocalDate
        -hh : double
        +asignarFaseo(nuevo : String, marcar : boolean) void
    }
    class ModoFaseo {
        <<abstract>>
        #clasificador : ClasificadorOficios
        +ejecutar(bd, apu, tareo, p) ResultadoFaseo
        #seleccionarObjetivo(bd, tareo, corte)* Set~Integer~
        #asignar(bloques, ctx)* void
    }
    class ModoRedNeuronal {
        -red : PaqueteRed
        -alcance : Alcance
    }
    class ModoCompletarLogico
    class EntrenadorRed {
        +entrenar(bd, corte, hist, ...) PaqueteRed
    }
    class RedNeuronalFaseo {
        -w1 : float[]
        -w2 : float[]
        +entrenar(x, y, w, epocas, ...) List~Epoca~
        +predecir(x : MatrizDispersa) double[][]
    }
    class PaqueteRed {
        -metricas : MetricasRed
        +probabilidadesPermitidas(fila, regla, sinContexto) Map
        +probabilidadMedia() double[]
    }
    class ClasificadorOficios {
        -cadena : List~ReglaFamilia~
        +getInstancia()$ ClasificadorOficios
        +clasificar(puesto, area, categoria, hist) ReglaOficio
    }
    class ReglaFamilia {
        <<abstract>>
        +aplica(ctx : ContextoOficio)* boolean
        +construir(ctx : ContextoOficio)* ReglaOficio
    }
    class DatosDashboard {
        +construir(bd, tareo, corte, res, red, n)$ DatosDashboard
        +getPersonal() List~HistorialTrabajador~
        +getFrentes() List~FrenteApu~
    }
    class RenderizadorDashboard {
        <<interface>>
        +renderizar(datos : DatosDashboard) Map
    }
    class RenderizadorSwing
    class ExportadorExcel {
        +exportar(original : byte[], c : ContenidoExportacion) byte[]
    }
    class PanelSeccion {
        <<abstract>>
        #sesion : SesionTrabajo
        +titulo()* String
        +refrescar()* void
    }
    class VistaDashboard {
        <<abstract>>
        +nombre()* String
        #actualizar(d : DatosDashboard)* void
        +aImagen() BufferedImage
    }

    SesionTrabajo "1" *-- "1" BaseDatosTareo : bd
    BaseDatosTareo "1" *-- "0..*" RegistroTareo : registros
    SesionTrabajo "1" o-- "0..1" PaqueteRed : red
    ModoFaseo <|-- ModoRedNeuronal
    ModoFaseo <|-- ModoCompletarLogico
    ModoRedNeuronal "0..*" --> "1" PaqueteRed : red
    EntrenadorRed ..> RedNeuronalFaseo : entrena
    EntrenadorRed ..> PaqueteRed : crea
    ModoFaseo --> ClasificadorOficios
    ClasificadorOficios "1" o-- "1..*" ReglaFamilia : cadena
    SesionTrabajo ..> DatosDashboard : construye
    SesionTrabajo "1" o-- "0..1" RenderizadorDashboard
    RenderizadorDashboard <|.. RenderizadorSwing
    SesionTrabajo ..> ExportadorExcel : exporta
    PanelSeccion --> SesionTrabajo
    PanelSeccion <|-- PanelDashboard
    PanelDashboard "1" *-- "5" VistaDashboard : vistas
```

</details>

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

Proyecto desarrollado por _[integrantes]_ para el curso _[curso]_, _[universidad]_, _[año]_.

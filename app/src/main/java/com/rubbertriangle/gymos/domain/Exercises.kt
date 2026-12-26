package com.rubbertriangle.gymos.domain

import java.text.Normalizer

private val M = mapOf("pe" to "Pecho", "es" to "Espalda", "do" to "Dorsales", "tr" to "Trapecio", "da" to "Deltoides anterior", "dl" to "Deltoides lateral", "dp" to "Deltoides posterior", "bi" to "Bíceps", "ti" to "Tríceps", "an" to "Antebrazos", "ab" to "Abdomen", "ob" to "Oblicuos", "cu" to "Cuádriceps", "is" to "Isquiotibiales", "gl" to "Glúteos", "ge" to "Gemelos", "ad" to "Aductores", "abd" to "Abductores", "lu" to "Lumbar", "ne" to "Cuello")
private val E = mapOf("B" to "Barra olímpica", "D" to "Mancuernas", "M" to "Máquina", "P" to "Poleas", "S" to "Multipower", "K" to "Kettlebell", "G" to "Bandas elásticas", "C" to "Peso corporal", "R" to "Anillas", "T" to "TRX", "L" to "Landmine", "O" to "Otros")
private val P = mapOf("eh" to "Empuje horizontal", "ev" to "Empuje vertical", "th" to "Tracción horizontal", "tv" to "Tracción vertical", "sq" to "Sentadilla", "hi" to "Bisagra de cadera", "lg" to "Zancada", "is" to "Aislamiento", "co" to "Core", "tp" to "Transporte", "ca" to "Cardio")

// nombre|principal|secundarios|equipo|patrón|nivel|flags: h=por mano, b=peso corporal, a=asistido, u=unilateral, t=tiempo, d=distancia
private const val DATA = """
Press banca|pe|ti,da|B|eh|2
Press banca inclinado|pe|da,ti|B|eh|2
Press banca declinado|pe|ti|B|eh|2
Press banca con mancuernas|pe|ti,da|D|eh|1|h
Press inclinado con mancuernas|pe|da,ti|D|eh|1|h
Press de pecho en máquina|pe|ti,da|M|eh|1
Press banca en multipower|pe|ti,da|S|eh|1
Aperturas con mancuernas|pe|da|D|is|2|h
Cruce de poleas|pe|da|P|is|1
Contractora (pec deck)|pe|da|M|is|1
Flexiones|pe|ti,da,ab|C|eh|1|b
Fondos en paralelas|pe|ti,da|C|eh|2|b
Fondos asistidos|pe|ti,da|M|eh|1|a
Fondos en anillas|pe|ti,da,ab|R|eh|3|b
Press militar|da|ti,dl,ab|B|ev|2
Press de hombro con mancuernas|da|ti,dl|D|ev|1|h
Press de hombro en máquina|da|ti,dl|M|ev|1
Press Arnold|da|dl,ti|D|ev|2|h
Press landmine|da|pe,ti|L|ev|1|u
Elevaciones laterales|dl|tr|D|is|1|h
Elevaciones laterales en polea|dl|tr|P|is|2|u
Elevaciones frontales|da|pe|D|is|1|h
Pájaros con mancuernas|dp|tr,es|D|is|1|h
Contractora inversa|dp|tr,es|M|is|1
Face pull|dp|tr,es|P|th|1
Remo al mentón|dl|tr,bi|B|tv|2
Encogimientos con barra|tr|an|B|is|1
Encogimientos con mancuernas|tr|an|D|is|1|h
Dominadas|do|bi,es|C|tv|2|b
Dominadas supinas|do|bi|C|tv|2|b
Dominadas asistidas|do|bi,es|M|tv|1|a
Jalón al pecho|do|bi,es|P|tv|1
Jalón agarre estrecho|do|bi|P|tv|1
Pullover en polea|do|ti|P|is|2
Remo con barra|es|do,bi,lu|B|th|2
Remo Pendlay|es|do,bi,lu|B|th|3
Remo con mancuerna a una mano|do|es,bi|D|th|1|u
Remo en polea baja|es|do,bi|P|th|1
Remo en máquina|es|do,bi|M|th|1
Remo en T|es|do,bi|L|th|2
Remo invertido|es|do,bi|C|th|1|b
Remo en TRX|es|do,bi,ab|T|th|1|b
Peso muerto|is|gl,lu,es,tr,an|B|hi|3
Peso muerto sumo|gl|is,ad,cu,lu|B|hi|3
Peso muerto rumano|is|gl,lu|B|hi|2
Peso muerto rumano con mancuernas|is|gl,lu|D|hi|1|h
Buenos días|is|lu,gl|B|hi|3
Hiperextensiones|lu|gl,is|C|hi|1|b
Sentadilla|cu|gl,ad,lu|B|sq|2
Sentadilla frontal|cu|gl,ab|B|sq|3
Sentadilla en multipower|cu|gl|S|sq|1
Sentadilla goblet|cu|gl,ab|K|sq|1
Sentadilla hack|cu|gl|M|sq|2
Prensa de piernas|cu|gl,ad|M|sq|1
Extensión de cuádriceps|cu||M|is|1
Zancadas con mancuernas|cu|gl,is|D|lg|1|hu
Zancadas caminando|gl|cu,is|D|lg|2|hu
Sentadilla búlgara|cu|gl|D|lg|3|hu
Subidas al cajón|gl|cu|D|lg|1|hu
Curl femoral tumbado|is|ge|M|is|1
Curl femoral sentado|is|ge|M|is|1
Curl nórdico|is|gl|C|is|3|b
Hip thrust|gl|is|B|hi|2
Puente de glúteo|gl|is|C|hi|1|b
Patada de glúteo en polea|gl|is|P|is|1|u
Swing con kettlebell|gl|is,lu,ab|K|hi|2
Aductores en máquina|ad||M|is|1
Abductores en máquina|abd|gl|M|is|1
Caminata lateral con banda|abd|gl|G|is|1|u
Elevación de gemelos de pie|ge||M|is|1
Elevación de gemelos sentado|ge||M|is|1
Curl con barra|bi|an|B|is|1
Curl barra Z|bi|an|B|is|1
Curl con mancuernas|bi|an|D|is|1|h
Curl martillo|bi|an|D|is|1|h
Curl inclinado|bi||D|is|2|h
Curl predicador|bi||M|is|1
Curl en polea|bi|an|P|is|1
Press francés|ti||B|is|2
Extensión de tríceps en polea|ti||P|is|1
Extensión sobre la cabeza en polea|ti||P|is|1
Press banca agarre cerrado|ti|pe,da|B|eh|2
Patada de tríceps|ti||D|is|1|u
Curl de muñeca|an||B|is|1
Curl inverso|an|bi|B|is|1
Paseo del granjero|an|tr,ab|D|tp|1|hd
Colgarse de la barra|an|do|C|tv|1|bt
Plancha|ab|ob,lu|C|co|1|bt
Plancha lateral|ob|ab|C|co|1|btu
Crunch|ab||C|co|1|b
Crunch en polea|ab|ob|P|co|1
Elevación de piernas colgado|ab|an|C|co|2|b
Rueda abdominal|ab|do,lu|O|co|3|b
Press Pallof|ob|ab|P|co|1|u
Giro ruso|ob|ab|C|co|1|b
Flexión de cuello|ne||O|is|2
Extensión de cuello|ne|tr|O|is|2
Cinta de correr|cu|ge,gl|M|ca|1|td
Bicicleta estática|cu|ge|M|ca|1|td
Remo ergómetro|es|cu,do|M|ca|1|td
"""

private val GUIDE = mapOf(
    "Empuje horizontal" to Triple("Escápulas retraídas y pies firmes. Baja controlando hasta el pecho y empuja manteniendo las muñecas sobre los codos.", "Rebotar la barra, abrir los codos a 90°, despegar los glúteos.", "Baja en 2–3 s y aplica fuerza al suelo con las piernas."),
    "Empuje vertical" to Triple("Glúteos y abdomen apretados. Empuja en línea recta hasta bloquear sobre la cabeza.", "Arquear la zona lumbar, adelantar la carga.", "Saca la cabeza «por la ventana» al final del recorrido."),
    "Tracción horizontal" to Triple("Torso estable. Lleva los codos hacia atrás juntando las escápulas y vuelve con control.", "Tirar con impulso, encoger los hombros.", "Piensa en llevar el codo a la cadera."),
    "Tracción vertical" to Triple("Inicia bajando las escápulas y tira con los codos hacia las costillas.", "Recorrido incompleto, balanceo.", "Estira del todo abajo en cada repetición."),
    "Sentadilla" to Triple("Inspira y bloquea el tronco. Baja con las rodillas siguiendo la punta de los pies y sube empujando todo el pie.", "Talones que se levantan, rodillas que colapsan hacia dentro.", "Profundidad que puedas controlar con la espalda neutra."),
    "Bisagra de cadera" to Triple("Lleva la cadera atrás con la espalda neutra y la carga pegada al cuerpo; extiende la cadera al subir.", "Redondear la espalda, convertirlo en sentadilla.", "Siente el estiramiento de isquios antes de invertir."),
    "Zancada" to Triple("Paso amplio y estable; baja en vertical y empuja con el pie delantero.", "Rodilla delantera hundida, perder el equilibrio por un apoyo estrecho.", "Empieza por tu lado débil."),
    "Aislamiento" to Triple("Fija las articulaciones que no intervienen y mueve con control en todo el recorrido.", "Usar inercia, recortar el recorrido.", "Pausa breve en la contracción."),
    "Core" to Triple("Costillas abajo y pelvis neutra; respira sin perder la tensión.", "Hundir la zona lumbar, tirar del cuello.", "Calidad antes que duración."),
    "Transporte" to Triple("Hombros atrás, tronco firme, pasos cortos.", "Inclinarse, encogerse.", "Aprieta fuerte el agarre."),
    "Cardio" to Triple("Mantén una intensidad que puedas sostener durante el tiempo previsto.", "Empezar demasiado fuerte.", "Usa la escala RPE para regular."),
)

private val MARKS = Regex("\\p{M}+")
private val PLAIN = java.util.concurrent.ConcurrentHashMap<String, String>()
/** Texto sin acentos y en minúsculas. Se guarda porque la búsqueda lo pide para más de 1.000 nombres. */
fun plain(s: String): String = PLAIN[s] ?: Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase().also { if (PLAIN.size < 6000) PLAIN[s] = it }
private fun slug(s: String) = plain(s).replace(Regex("[^a-z0-9]+"), "-").trimEnd('-')

internal fun guideFor(pattern: String) = GUIDE.getValue(pattern)

private val BASE: List<Exercise> = DATA.trim().lines().map { line ->
    val f = line.split("|")
    val flags = f.getOrElse(6) { "" }
    val pattern = P.getValue(f[4])
    val guide = GUIDE.getValue(pattern)
    Exercise(
        id = slug(f[0]), name = f[0], primary = M.getValue(f[1]),
        secondary = if (f[2].isEmpty()) emptyList() else f[2].split(",").map { M.getValue(it) },
        equipment = E.getValue(f[3]), pattern = pattern, level = LEVELS[f[5].toInt() - 1],
        mode = if ('a' in flags) "assisted" else if ('b' in flags) "bodyweight" else if ('h' in flags) "perHand" else "total",
        measure = if ('t' in flags) "time" else if ('d' in flags) "distance" else "reps",
        unilateral = 'u' in flags, instructions = guide.first, mistakes = guide.second, tips = guide.third,
        increment = if (f[3] == "D") 2.0 else if (f[3] == "M" || f[3] == "P") 5.0 else 2.5,
        rest = if (f[4] == "is" || f[4] == "co") 75.0 else null,
    )
}

// Inglés: mismo orden que DATA.
private val NAMES_EN = """
Bench press
Incline bench press
Decline bench press
Dumbbell bench press
Incline dumbbell press
Machine chest press
Smith machine bench press
Dumbbell fly
Cable crossover
Pec deck
Push-up
Parallel bar dip
Assisted dip
Ring dip
Overhead press
Dumbbell shoulder press
Machine shoulder press
Arnold press
Landmine press
Lateral raise
Cable lateral raise
Front raise
Dumbbell reverse fly
Reverse pec deck
Face pull
Upright row
Barbell shrug
Dumbbell shrug
Pull-up
Chin-up
Assisted pull-up
Lat pulldown
Close-grip pulldown
Cable pullover
Barbell row
Pendlay row
One-arm dumbbell row
Seated cable row
Machine row
T-bar row
Inverted row
TRX row
Deadlift
Sumo deadlift
Romanian deadlift
Dumbbell Romanian deadlift
Good morning
Back extension
Squat
Front squat
Smith machine squat
Goblet squat
Hack squat
Leg press
Leg extension
Dumbbell lunge
Walking lunge
Bulgarian split squat
Step-up
Lying leg curl
Seated leg curl
Nordic curl
Hip thrust
Glute bridge
Cable glute kickback
Kettlebell swing
Hip adduction machine
Hip abduction machine
Banded lateral walk
Standing calf raise
Seated calf raise
Barbell curl
EZ-bar curl
Dumbbell curl
Hammer curl
Incline curl
Preacher curl
Cable curl
Skull crusher
Triceps pushdown
Cable overhead extension
Close-grip bench press
Triceps kickback
Wrist curl
Reverse curl
Farmer's walk
Dead hang
Plank
Side plank
Crunch
Cable crunch
Hanging leg raise
Ab wheel rollout
Pallof press
Russian twist
Neck flexion
Neck extension
Treadmill
Stationary bike
Rowing machine
""".trim().lines()

private val GUIDE_EN = mapOf(
    "Empuje horizontal" to Triple("Shoulder blades back and feet planted. Lower under control to the chest and press with wrists stacked over elbows.", "Bouncing the bar, flaring elbows to 90°, lifting the glutes.", "Take 2–3 s to lower and drive through your legs."),
    "Empuje vertical" to Triple("Glutes and abs tight. Press in a straight line to lockout overhead.", "Arching the lower back, letting the weight drift forward.", "Push your head through at the top."),
    "Tracción horizontal" to Triple("Keep the torso still. Drive the elbows back, squeeze the shoulder blades and return under control.", "Using momentum, shrugging.", "Think of taking your elbow to your hip."),
    "Tracción vertical" to Triple("Start by pulling the shoulder blades down, then drive the elbows to your ribs.", "Partial range, swinging.", "Stretch fully at the bottom of every rep."),
    "Sentadilla" to Triple("Breathe in and brace. Descend with knees tracking your toes and drive up through the whole foot.", "Heels lifting, knees caving in.", "Go as deep as you can with a neutral spine."),
    "Bisagra de cadera" to Triple("Push the hips back with a neutral spine and the weight close; extend the hips to come up.", "Rounding the back, turning it into a squat.", "Feel the hamstring stretch before reversing."),
    "Zancada" to Triple("Long, stable step; go straight down and push through the front foot.", "Front knee caving, losing balance with a narrow stance.", "Start with your weaker side."),
    "Aislamiento" to Triple("Lock the joints that aren't working and move under control through the full range.", "Using momentum, cutting the range short.", "Pause briefly at the contraction."),
    "Core" to Triple("Ribs down, neutral pelvis; breathe without losing tension.", "Lower back sagging, pulling on the neck.", "Quality before duration."),
    "Transporte" to Triple("Shoulders back, braced trunk, short steps.", "Leaning, shrugging.", "Grip hard."),
    "Cardio" to Triple("Hold an intensity you can sustain for the planned time.", "Starting too hard.", "Use the RPE scale to pace yourself."),
)

val EXERCISES: List<Exercise> by lazy { withCatalog(BASE) }

private val INDEX by lazy { BASE.withIndex().associate { (i, e) -> e.id to i } }

/** Versión en el idioma activo de un ejercicio del catálogo; el id no cambia. */
fun localized(e: Exercise): Exercise {
    if (!Lang.en) return e
    val guide = GUIDE_EN.getValue(e.pattern)
    // Los importados conservan su nombre en español; la guía sí se traduce.
    val i = INDEX[e.id] ?: return if (e.number == null) e else e.copy(instructions = guide.first, mistakes = guide.second, tips = guide.third)
    return e.copy(name = NAMES_EN[i], instructions = guide.first, mistakes = guide.second, tips = guide.third)
}

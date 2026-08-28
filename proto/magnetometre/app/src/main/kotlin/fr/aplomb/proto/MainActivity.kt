package fr.aplomb.proto

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

/**
 * Prototype du point de bascule — voir `docs/ROADMAP.md`.
 *
 * Il répond à cinq questions, et rien d'autre :
 *
 *  1. `TYPE_MAGNETIC_FIELD_UNCALIBRATED` est-il exposé, et à quelle cadence
 *     réelle ?
 *  2. Un montant métallique produit-il une anomalie franchement au-dessus du
 *     bruit, au contact ?
 *  3. Une vis de placo seule aussi ? C'est ce qui décide si l'outil fonctionne
 *     sur ossature bois.
 *  4. L'anomalie survit-elle à une plaque de 13 mm, et disparaît à quelle
 *     distance ?
 *  5. Le bruit de fond d'une pièce ordinaire laisse-t-il un rapport
 *     signal/bruit exploitable ?
 *
 * **Ce n'est pas du code d'application.** Il n'affiche rien de joli, il
 * n'implémente aucun algorithme de détection, et il sera jeté. Son seul
 * livrable durable est ses traces, au format de `METROLOGIE.md` M7.2, qui
 * deviennent les premières entrées de `traces/`.
 *
 * Ce qu'il n'implémente délibérément pas : la baseline glissante et son gel
 * (M4.3, M4.4), le seuil adaptatif (M4.5), la recherche de flancs (M4.6). Ces
 * algorithmes vivront en Dart pur, où ils se testent en millisecondes et se
 * rejouent sur les traces que ce proto produit. Les écrire ici reviendrait à
 * les régler à l'œil sur un mur, ce que tout le dispositif existe pour éviter.
 */
class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var magneto: Sensor? = null
    private var accel: Sensor? = null
    private var gyro: Sensor? = null

    /** Les capteurs poussent sur leur propre thread : à 3 x 100 Hz, écrire le
     *  CSV depuis le thread d'interface ferait perdre des échantillons. */
    private lateinit var sensorThread: HandlerThread
    private lateinit var sensorHandler: Handler
    private val uiHandler = Handler(Looper.getMainLooper())

    // Dernières valeurs, lues par l'interface, écrites par le thread capteur.
    @Volatile private var norme = 0.0
    @Volatile private var biaisConstructeur = "—"
    @Volatile private var reference = Double.NaN
    @Volatile private var echantillonsMagneto = 0L
    @Volatile private var cadenceHz = 0.0
    @Volatile private var note = ""

    // Fenêtre glissante d'une seconde pour la cadence réelle (question 1).
    private var fenetreDebutNs = 0L
    private var fenetreCompte = 0

    private var writer: BufferedWriter? = null
    private var fichier: File? = null
    private var debutSessionNs = 0L

    private lateinit var champNom: EditText
    private lateinit var grandChiffre: TextView
    private lateinit var detail: TextView
    private lateinit var inventaire: TextView
    private lateinit var etatNote: TextView
    private lateinit var boutonEnregistrer: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        magneto = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED)
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        setContentView(construireInterface())
        inventaire.text = inventaireCapteurs()

        sensorThread = HandlerThread("capteurs").apply { start() }
        sensorHandler = Handler(sensorThread.looper)
    }

    // ---------------------------------------------------------------- capteurs

    /**
     * Réponse à la question 1, affichée au lancement.
     *
     * `getMinDelay()` est la cadence **maximale annoncée** par le pilote, en
     * microsecondes. Elle ne dit pas ce que l'appareil accordera réellement :
     * c'est la cadence mesurée pendant l'enregistrement qui fait foi, et c'est
     * pour ça qu'elle est affichée à côté.
     */
    private fun inventaireCapteurs(): String {
        val lignes = StringBuilder()

        val m = magneto
        if (m == null) {
            lignes.append("MAGNETIC_FIELD_UNCALIBRATED : ABSENT\n")
            lignes.append("  → cet appareil ne peut pas servir. Le capteur\n")
            lignes.append("    calibré n'est pas un repli (M4.1).\n")
        } else {
            lignes.append("MAGNETIC_FIELD_UNCALIBRATED : présent\n")
            lignes.append("  ${m.name} / ${m.vendor}\n")
            lignes.append("  résolution déclarée ${fmt(m.resolution.toDouble(), 4)} µT")
            lignes.append("   ·  plage ±${fmt(m.maximumRange.toDouble(), 0)} µT\n")
            lignes.append("  cadence max annoncée ")
            lignes.append(if (m.minDelay > 0) "${1_000_000 / m.minDelay} Hz\n" else "inconnue\n")
        }

        lignes.append("\nACCELEROMETER : ${if (accel != null) "présent" else "ABSENT"}")
        lignes.append("\nGYROSCOPE : ${if (gyro != null) "présent" else "ABSENT"}")

        // Le magnétomètre calibré n'est listé que pour montrer qu'il existe et
        // qu'on ne l'utilise pas. Voir M4.1 : sa correction hard iron adaptative
        // fait disparaître l'anomalie recherchée en quelques secondes.
        val calibre = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        lignes.append("\nMAGNETIC_FIELD (calibré) : ")
        lignes.append(if (calibre != null) "présent — NON UTILISÉ (M4.1)" else "absent")

        return lignes.toString()
    }

    override fun onResume() {
        super.onResume()
        // SENSOR_DELAY_FASTEST : on veut savoir ce que l'appareil sait faire,
        // pas ce qu'un compromis d'application lui demande.
        magneto?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, sensorHandler)
        }
        accel?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, sensorHandler)
        }
        gyro?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, sensorHandler)
        }
        uiHandler.post(rafraichir)
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        uiHandler.removeCallbacks(rafraichir)
        // Mise en arrière-plan pendant un enregistrement : on ferme proprement
        // plutôt que de laisser un fichier tronqué sans le dire.
        if (writer != null) arreter()
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorThread.quitSafely()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        val nom = when (event.sensor.type) {
            Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> "magneto_uncal"
            Sensor.TYPE_ACCELEROMETER -> "accel"
            Sensor.TYPE_GYROSCOPE -> "gyro"
            else -> return
        }

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        if (nom == "magneto_uncal") {
            norme = sqrt((x * x + y * y + z * z).toDouble())
            echantillonsMagneto++

            // Les valeurs 3 à 5 sont l'estimation de biais du constructeur.
            // Affichées comme preuve qu'on est bien sur le capteur non calibré —
            // le capteur calibré n'en a que trois. **Jamais soustraites** : c'est
            // exactement la correction que M4.1 refuse.
            if (event.values.size >= 6) {
                biaisConstructeur = "${fmt(event.values[3].toDouble(), 1)} / " +
                    "${fmt(event.values[4].toDouble(), 1)} / " +
                    fmt(event.values[5].toDouble(), 1)
            }

            if (fenetreDebutNs == 0L) fenetreDebutNs = event.timestamp
            fenetreCompte++
            val ecoule = event.timestamp - fenetreDebutNs
            if (ecoule >= 1_000_000_000L) {
                cadenceHz = fenetreCompte * 1e9 / ecoule
                fenetreDebutNs = event.timestamp
                fenetreCompte = 0
            }
        }

        // Format M7.2, à la lettre : t_ns,capteur,x,y,z,note
        // `event.timestamp` est l'horodatage monotone rendu par le capteur. Il
        // n'est ni recalé sur l'horloge système, ni converti, ni remis à zéro —
        // c'est ce que M1.5 exige, et ce qui rend la trace rejouable.
        writer?.let { w ->
            try {
                w.append(event.timestamp.toString()).append(',')
                    .append(nom).append(',')
                    .append(fmt(x.toDouble(), 4)).append(',')
                    .append(fmt(y.toDouble(), 4)).append(',')
                    .append(fmt(z.toDouble(), 4)).append(',')
                    .append(note).append('\n')
            } catch (e: Exception) {
                uiHandler.post { toast("Écriture impossible : ${e.message}") }
            }
        }
    }

    // ------------------------------------------------------- enregistrement

    private fun demarrer() {
        if (magneto == null) {
            toast("Pas de magnétomètre non calibré — rien à enregistrer.")
            return
        }
        val dossier = File(getExternalFilesDir(null), "traces").apply { mkdirs() }
        val horodatage = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val nom = champNom.text.toString().trim()
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .ifEmpty { "sans-nom" }
        val f = File(dossier, "$horodatage-$nom.csv")

        try {
            val w = BufferedWriter(FileWriter(f), 1 shl 16)
            w.append("t_ns,capteur,x,y,z,note\n")
            fichier = f
            writer = w
            debutSessionNs = System.nanoTime()
            echantillonsMagneto = 0
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            boutonEnregistrer.text = "ARRÊTER"
            boutonEnregistrer.setBackgroundColor(Color.rgb(150, 30, 30))
            champNom.isEnabled = false
        } catch (e: Exception) {
            toast("Ouverture impossible : ${e.message}")
        }
    }

    private fun arreter() {
        val w = writer ?: return
        writer = null
        try {
            w.flush()
            w.close()
        } catch (e: Exception) {
            toast("Fermeture incomplète : ${e.message}")
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        boutonEnregistrer.text = "ENREGISTRER"
        boutonEnregistrer.setBackgroundColor(Color.rgb(30, 110, 60))
        champNom.isEnabled = true

        val f = fichier
        if (f != null) {
            val ko = f.length() / 1024
            toast("${f.name} — $ko Ko")
        }
    }

    // --------------------------------------------------------------- interface

    private val rafraichir = object : Runnable {
        override fun run() {
            val ref = reference
            grandChiffre.text = if (ref.isNaN()) {
                fmt(norme, 1) + " µT"
            } else {
                val d = norme - ref
                "${fmt(norme, 1)} µT\nΔ ${if (d >= 0) "+" else ""}${fmt(d, 1)}"
            }

            val duree = if (writer != null) (System.nanoTime() - debutSessionNs) / 1_000_000_000 else 0
            detail.text = buildString {
                append("cadence réelle  ${fmt(cadenceHz, 1)} Hz\n")
                append("biais constructeur  $biaisConstructeur µT\n")
                append("référence  ${if (reference.isNaN()) "non posée" else fmt(reference, 1) + " µT"}\n")
                if (writer != null) {
                    append("\nEN COURS  ·  ${duree}s  ·  $echantillonsMagneto éch. magnéto\n")
                    append(fichier?.name ?: "")
                } else {
                    append("\nà l'arrêt")
                }
            }

            etatNote.text = "note : " + note.ifEmpty { "(vide)" }
            uiHandler.postDelayed(this, 100)
        }
    }

    private fun construireInterface(): ScrollView {
        val racine = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(24, 24, 24, 24)
        }

        champNom = EditText(this).apply {
            hint = "nom de la session — ex. cloison-ba13-montant"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
        }
        racine.addView(champNom)

        grandChiffre = TextView(this).apply {
            textSize = 44f
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        racine.addView(grandChiffre)

        detail = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.rgb(180, 180, 180))
            typeface = Typeface.MONOSPACE
        }
        racine.addView(detail)

        boutonEnregistrer = Button(this).apply {
            text = "ENREGISTRER"
            textSize = 22f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(30, 110, 60))
            setOnClickListener { if (writer == null) demarrer() else arreter() }
        }
        racine.addView(boutonEnregistrer, hauteur(160))

        // La référence est **posée à la main**, sur une zone que l'opérateur
        // déclare vide. Aucune baseline automatique ici : un zéro qui se pose
        // tout seul est précisément ce que M3.5 interdit dans l'application, et
        // sur un proto il ferait douter de chaque mesure.
        racine.addView(
            Button(this).apply {
                text = "POSER LA RÉFÉRENCE ICI"
                textSize = 16f
                setOnClickListener {
                    reference = norme
                    toast("Référence : ${fmt(norme, 1)} µT")
                }
            },
            hauteur(120),
        )
        racine.addView(
            Button(this).apply {
                text = "effacer la référence"
                textSize = 13f
                setOnClickListener { reference = Double.NaN }
            },
            hauteur(90),
        )

        // Les notes. Sans elles la trace ne prouve rien (M7.2) : elle n'a pas de
        // vérité terrain. Une note est un **état** — elle s'écrit sur chaque
        // ligne jusqu'à ce qu'on en change — parce que c'est ce qui permet au
        // dépouillement de découper la trace en segments comparables.
        val titreNotes = TextView(this).apply {
            text = "\nNOTE D'OPÉRATEUR — ce que tu vois, au moment où tu le vois"
            textSize = 13f
            setTextColor(Color.rgb(140, 140, 140))
        }
        racine.addView(titreNotes)

        etatNote = TextView(this).apply {
            textSize = 20f
            setTextColor(Color.rgb(255, 200, 80))
            typeface = Typeface.MONOSPACE
            setPadding(0, 8, 0, 8)
        }
        racine.addView(etatNote)

        for (rangee in listOf(
            listOf("rien", "vis"),
            listOf("montant", "tube"),
            listOf("boitier", "(vide)"),
        )) {
            val ligne = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (libelle in rangee) {
                ligne.addView(
                    Button(this).apply {
                        text = libelle
                        textSize = 17f
                        setOnClickListener {
                            note = if (libelle == "(vide)") "" else libelle
                        }
                    },
                    LinearLayout.LayoutParams(0, 130, 1f),
                )
            }
            racine.addView(ligne)
        }

        inventaire = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(150, 200, 150))
            typeface = Typeface.MONOSPACE
            setPadding(0, 32, 0, 0)
        }
        racine.addView(inventaire)

        return ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(racine, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }

    private fun hauteur(px: Int) = LinearLayout.LayoutParams(MATCH_PARENT, px)

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    /** Locale.US imposée : le CSV doit porter des points décimaux, pas les
     *  virgules de la locale française — qui seraient aussi les séparateurs. */
    private fun fmt(v: Double, decimales: Int) =
        String.format(Locale.US, "%.${decimales}f", v)
}

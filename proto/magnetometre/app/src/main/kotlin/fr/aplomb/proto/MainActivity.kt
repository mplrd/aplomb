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
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

/**
 * Prototype du point de bascule — voir `docs/ROADMAP.md` et le README voisin.
 *
 * **Ce n'est pas du code d'application.** Il sera jeté. Il n'implémente aucun
 * algorithme de détection : ni baseline (M4.3), ni gel (M4.4), ni seuil
 * adaptatif (M4.5). Ceux-là vivront en Dart pur, réglés sur les traces que ce
 * proto produit. Son seul livrable durable est ses traces, au format M7.2.
 *
 * L'écran tient en quatre éléments et **ne défile pas**. La première version
 * empilait un champ de saisie, deux zones de diagnostic et six boutons dans un
 * ScrollView : le champ prenait le focus au lancement, l'écran défilait, et la
 * mesure passait sous la barre de titre. Sur un instrument, la mesure est le
 * premier élément et rien ne bouge sous elle.
 *
 * Tout le diagnostic est parti dans `Log.i("aplomb", …)`, lisible depuis le
 * poste de travail par `adb logcat -s aplomb`. Ça permet de suivre un relevé
 * sans demander à l'opérateur de décrire son écran.
 */
class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var magneto: Sensor? = null
    private var accel: Sensor? = null
    private var gyro: Sensor? = null

    /** Les capteurs poussent sur leur propre thread : à 3 × 100 Hz, écrire le
     *  CSV depuis le thread d'interface ferait perdre des échantillons. */
    private lateinit var sensorThread: HandlerThread
    private lateinit var sensorHandler: Handler
    private val uiHandler = Handler(Looper.getMainLooper())

    @Volatile private var norme = 0.0
    @Volatile private var amplitude = 0.0

    /**
     * Référence posée à la main par l'opérateur, sur une zone qu'il déclare
     * vide. `NaN` tant qu'elle ne l'est pas.
     *
     * Elle a été retirée d'une version intermédiaire par souci de simplicité,
     * puis remise après le premier relevé sur cloison : sans elle, l'écran
     * n'affiche que l'amplitude sur trois secondes, qui **retombe à zéro dès
     * qu'on s'immobilise**. L'opérateur qui s'arrête sur un rail pour le
     * marquer au crayon voit donc l'indication s'éteindre — c'est exactement
     * le défaut que M4.4 décrit pour la baseline, atteint par un autre chemin.
     *
     * Elle ne se pose jamais toute seule (M3.5) : un zéro automatique est ce
     * qui transforme un instrument en gadget, et sur un proto il ferait douter
     * de chaque mesure.
     */
    @Volatile private var reference = Double.NaN
    @Volatile private var echantillons = 0L
    @Volatile private var cadenceHz = 0.0
    @Volatile private var note = ""

    /**
     * Amplitude sur les trois dernières secondes — min/max, rien de plus.
     *
     * C'est ce qui manquait au premier essai sur le terrain : la norme seule ne
     * montre pas qu'il se passe quelque chose. Un champ à 616 µT qui varie de
     * 12 µT quand on approche un objet se lit d'un coup d'œil ici, alors qu'il
     * faut fixer le grand chiffre pour le voir bouger.
     *
     * Ce n'est **pas** une baseline et ça ne détecte rien.
     */
    private val fenetre = ArrayDeque<Pair<Long, Double>>()

    private var fenetreDebutNs = 0L
    private var fenetreCompte = 0

    private var writer: BufferedWriter? = null
    private var fichier: File? = null
    private var debutSessionNs = 0L

    private lateinit var vueAmplitude: TextView
    private lateinit var vueNorme: TextView
    private lateinit var vueEtat: TextView
    private lateinit var boutonEnregistrer: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        magneto = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED)
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        // Android 15 (API 35) impose l'edge-to-edge a toute application ciblant
        // ce niveau : le contenu remonte derriere l'heure et les icones. Un
        // `fitsSystemWindows` sur la vue racine ne suffit pas — c'est a la
        // fenetre qu'il faut le dire, et l'API native existe depuis API 30.
        // A retenir pour le lot 1 : cote Flutter, ce sera SafeArea.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(true)
        }

        setContentView(construireInterface())
        journaliserInventaire()

        sensorThread = HandlerThread("capteurs").apply { start() }
        sensorHandler = Handler(sensorThread.looper)
    }

    // ---------------------------------------------------------------- capteurs

    /**
     * Réponse à la question 1 du protocole, envoyée dans logcat plutôt qu'à
     * l'écran : on la lit une fois, au début, depuis le poste de travail.
     *
     * `getMinDelay()` est la cadence **maximale annoncée** par le pilote. Elle
     * ne dit pas ce que l'appareil accordera : c'est la cadence mesurée pendant
     * l'enregistrement qui fait foi.
     */
    private fun journaliserInventaire() {
        val m = magneto
        if (m == null) {
            Log.i(TAG, "MAGNETO_UNCAL : ABSENT — cet appareil ne peut pas servir.")
            Log.i(TAG, "  Le capteur calibre n'est pas un repli (M4.1).")
        } else {
            Log.i(TAG, "MAGNETO_UNCAL : ${m.name} / ${m.vendor}")
            Log.i(TAG, "  resolution ${m.resolution} uT · plage +-${m.maximumRange} uT")
            Log.i(
                TAG,
                "  cadence max annoncee " +
                    if (m.minDelay > 0) "${1_000_000 / m.minDelay} Hz" else "inconnue",
            )
        }

        Log.i(TAG, "ACCEL : ${accel?.let { "${it.name} / ${it.vendor}" } ?: "ABSENT"}")

        // Beaucoup d'appareils d'entree de gamme n'ont pas de gyroscope MEMS et
        // exposent un capteur virtuel, reconstruit depuis l'accelerometre et le
        // magnetometre. Android ne le signale par aucun drapeau : le nom est le
        // seul indice. Sans consequence sur la detection magnetique, mais M2.1
        // et M5 ne tiennent pas sur un tel appareil.
        val g = gyro
        Log.i(TAG, "GYRO : ${g?.let { "${it.name} / ${it.vendor}" } ?: "ABSENT"}")
        if (g != null && g.name.contains("virt", ignoreCase = true)) {
            Log.i(TAG, "  -> VIRTUEL, pas un gyroscope physique. M2.1 et M5 ne tiennent pas.")
        }

        val calibre = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        Log.i(TAG, "MAGNETO calibre : ${if (calibre != null) "present" else "absent"} — NON UTILISE (M4.1)")
    }

    override fun onResume() {
        super.onResume()
        // SENSOR_DELAY_FASTEST vaut 0 us, ce qui exige la permission
        // HIGH_SAMPLING_RATE_SENSORS depuis Android 12 — declaree au manifeste.
        // On veut savoir ce que l'appareil sait faire, pas ce qu'un compromis
        // d'application lui demande.
        for (capteur in listOfNotNull(magneto, accel, gyro)) {
            sensorManager.registerListener(
                this, capteur, SensorManager.SENSOR_DELAY_FASTEST, sensorHandler,
            )
        }
        uiHandler.post(rafraichir)
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        uiHandler.removeCallbacks(rafraichir)
        // Mise en arriere-plan pendant un enregistrement : on ferme proprement
        // plutot que de laisser un fichier tronque sans le dire.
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
            echantillons++

            fenetre.addLast(event.timestamp to norme)
            while (fenetre.isNotEmpty() &&
                event.timestamp - fenetre.first().first > 3_000_000_000L
            ) {
                fenetre.removeFirst()
            }
            if (fenetre.size > 1) {
                var mini = Double.MAX_VALUE
                var maxi = -Double.MAX_VALUE
                for ((_, v) in fenetre) {
                    if (v < mini) mini = v
                    if (v > maxi) maxi = v
                }
                amplitude = maxi - mini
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

        // Format M7.2, a la lettre : t_ns,capteur,x,y,z,note
        // `event.timestamp` est l'horodatage monotone rendu par le capteur : ni
        // recale sur l'horloge systeme, ni converti, ni remis a zero. C'est ce
        // que M1.5 exige, et ce qui rend la trace rejouable a l'identique.
        writer?.let { w ->
            try {
                w.append(event.timestamp.toString()).append(',')
                    .append(nom).append(',')
                    .append(fmt(x.toDouble(), 4)).append(',')
                    .append(fmt(y.toDouble(), 4)).append(',')
                    .append(fmt(z.toDouble(), 4)).append(',')
                    .append(note).append('\n')
            } catch (e: Exception) {
                Log.e(TAG, "ecriture impossible : ${e.message}")
            }
        }
    }

    // ------------------------------------------------------- enregistrement

    private fun demarrer() {
        if (magneto == null) {
            Log.i(TAG, "pas de magnetometre non calibre — rien a enregistrer")
            return
        }
        val dossier = File(getExternalFilesDir(null), "traces").apply { mkdirs() }
        // Pas de nom saisi a l'ecran : le champ de texte etait la cause du
        // defilement qui masquait la mesure. L'horodatage suffit a distinguer
        // les sessions, et on renomme au moment du `adb pull`, sur le poste ou
        // c'est plus facile a taper.
        val f = File(dossier, SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".csv")

        try {
            val w = BufferedWriter(FileWriter(f), 1 shl 16)
            w.append("t_ns,capteur,x,y,z,note\n")
            fichier = f
            writer = w
            debutSessionNs = System.nanoTime()
            echantillons = 0
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            boutonEnregistrer.text = "ARRETER"
            boutonEnregistrer.setBackgroundColor(ROUGE)
            Log.i(TAG, "DEBUT ${f.name}")
        } catch (e: Exception) {
            Log.e(TAG, "ouverture impossible : ${e.message}")
        }
    }

    private fun arreter() {
        val w = writer ?: return
        writer = null
        try {
            w.flush()
            w.close()
        } catch (e: Exception) {
            Log.e(TAG, "fermeture incomplete : ${e.message}")
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        boutonEnregistrer.text = "ENREGISTRER"
        boutonEnregistrer.setBackgroundColor(VERT)
        note = ""
        fichier?.let { Log.i(TAG, "FIN ${it.name} — ${it.length() / 1024} Ko") }
    }

    // --------------------------------------------------------------- interface

    private val rafraichir = object : Runnable {
        private var dernierLog = 0L

        override fun run() {
            // Tant que la référence n'est pas posée, on affiche la variation
            // sur 3 s — utile pour repérer qu'il se passe quelque chose en
            // balayant. Une fois posée, l'écart à la référence prend la place :
            // lui ne retombe pas quand on s'immobilise sur un rail.
            val ref = reference
            if (ref.isNaN()) {
                vueAmplitude.text = fmt(amplitude, 1)
                vueAmplitude.setTextColor(if (amplitude >= 2.0) JAUNE else Color.WHITE)
                vueNorme.text = "µT de variation sur 3 s   ·   champ ${fmt(norme, 1)} µT"
            } else {
                val ecart = norme - ref
                vueAmplitude.text = (if (ecart >= 0) "+" else "") + fmt(ecart, 1)
                vueAmplitude.setTextColor(
                    if (kotlin.math.abs(ecart) >= 2.0) JAUNE else Color.WHITE,
                )
                vueNorme.text =
                    "µT d'ecart a la reference (${fmt(ref, 1)})   ·   champ ${fmt(norme, 1)} µT"
            }

            // L'etat d'enregistrement se lit en un dixieme de seconde, ou il ne
            // se lit pas. Une session entiere de releves a ete perdue le
            // 30 aout parce que cette ligne etait en bas de l'ecran, en petit,
            // sous la barre de navigation : l'application mesurait, affichait,
            // et n'ecrivait rien — sans que ca se voie.
            val duree = if (writer != null) (System.nanoTime() - debutSessionNs) / 1_000_000_000 else 0
            if (writer != null) {
                vueEtat.text =
                    "● ENREGISTRE   ${duree}s   $echantillons ech.   note « ${note.ifEmpty { "AUCUNE" }} »"
                vueEtat.setBackgroundColor(ROUGE)
                vueEtat.setTextColor(Color.WHITE)
            } else {
                vueEtat.text = "AUCUN ENREGISTREMENT EN COURS   ·   ${fmt(cadenceHz, 0)} Hz"
                vueEtat.setBackgroundColor(Color.rgb(60, 60, 60))
                vueEtat.setTextColor(Color.rgb(200, 200, 200))
            }

            // Une ligne par seconde dans logcat : c'est ce qui permet de suivre
            // un releve depuis le poste de travail, sans demander a l'operateur
            // de decrire ce qu'il voit.
            val maintenant = System.nanoTime()
            if (maintenant - dernierLog > 1_000_000_000L) {
                dernierLog = maintenant
                Log.i(
                    TAG,
                    "norme=${fmt(norme, 1)} ampl3s=${fmt(amplitude, 1)} " +
                        "hz=${fmt(cadenceHz, 0)} note=${note.ifEmpty { "-" }} " +
                        "enreg=${if (writer != null) "oui" else "non"}",
                )
            }

            uiHandler.postDelayed(this, 100)
        }
    }

    /**
     * Quatre éléments, pas de ScrollView, pas de champ de saisie.
     *
     * Les poids donnent à la mesure la moitié de la hauteur : c'est le seul
     * élément qu'on regarde de loin, une main occupée par autre chose.
     */
    private fun construireInterface(): LinearLayout {
        val racine = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            // Android 15 (API 35) impose l'edge-to-edge a toute application qui
            // cible ce niveau ou au-dela : sans ca, le contenu remonte derriere
            // l'heure et les icones systeme. C'est ce qui rendait la bande
            // d'etat illisible — la seule chose qu'on voulait rendre evidente.
            // A retenir pour le lot 1 : cote Flutter, ce sera SafeArea.
            fitsSystemWindows = true
        }

        // L'etat d'abord, en haut, sur toute la largeur et sur fond colore.
        // Il etait en bas de l'ecran, en petit et sous la barre de navigation :
        // c'est ce qui a coute une session de releves entiere.
        vueEtat = TextView(this).apply {
            textSize = 15f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 18)
        }
        racine.addView(vueEtat, poids(0f))

        vueAmplitude = TextView(this).apply {
            textSize = 90f
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        racine.addView(vueAmplitude, poids(5f))

        vueNorme = TextView(this).apply {
            textSize = 15f
            setTextColor(GRIS)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        racine.addView(vueNorme, poids(0f))

        boutonEnregistrer = Button(this).apply {
            text = "ENREGISTRER"
            textSize = 26f
            setTextColor(Color.WHITE)
            setBackgroundColor(VERT)
            setOnClickListener { if (writer == null) demarrer() else arreter() }
        }
        racine.addView(boutonEnregistrer, poids(2f))

        // Trois notes, pas six. Sans note d'operateur une trace ne prouve rien
        // (M7.2) ; avec six boutons, personne n'en appuie aucun.
        val ligne = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (libelle in listOf("RIEN", "VIS", "MONTANT")) {
            ligne.addView(
                Button(this).apply {
                    text = libelle
                    textSize = 19f
                    setOnClickListener {
                        note = libelle.lowercase()
                        Log.i(TAG, "note -> $note")
                    }
                },
                LinearLayout.LayoutParams(0, MATCH_PARENT, 1f),
            )
        }
        racine.addView(ligne, poids(2f))

        // Un appui pose la reference, un appui long l'efface. Elle ne se pose
        // jamais toute seule (M3.5).
        racine.addView(
            Button(this).apply {
                text = "POSER LA REFERENCE ICI  (appui long : effacer)"
                textSize = 15f
                setOnClickListener {
                    reference = norme
                    Log.i(TAG, "reference posee a ${fmt(norme, 1)} uT")
                }
                setOnLongClickListener {
                    reference = Double.NaN
                    Log.i(TAG, "reference effacee")
                    true
                }
            },
            poids(1f),
        )

        // La barre de navigation du systeme mange le bas de l'ecran : sans
        // cette marge, le dernier element y disparait a moitie.
        racine.addView(
            TextView(this).apply { setPadding(0, 0, 0, 90) },
            poids(0f),
        )

        return racine
    }

    private fun poids(p: Float) =
        LinearLayout.LayoutParams(MATCH_PARENT, 0, p).apply {
            if (p == 0f) height = LinearLayout.LayoutParams.WRAP_CONTENT
        }

    /** Locale.US imposée : le CSV doit porter des points décimaux, pas les
     *  virgules de la locale française — qui seraient aussi les séparateurs. */
    private fun fmt(v: Double, decimales: Int) =
        String.format(Locale.US, "%.${decimales}f", v)

    private companion object {
        const val TAG = "aplomb"
        val VERT = Color.rgb(30, 110, 60)
        val ROUGE = Color.rgb(150, 30, 30)
        val JAUNE = Color.rgb(255, 200, 80)
        val GRIS = Color.rgb(150, 150, 150)
    }
}

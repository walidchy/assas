package ma.assas.core.questions

import ma.assas.core.model.Grade
import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import kotlin.random.Random

/**
 * Makes French conjugation questions, so that French does not run out either.
 *
 * Regular verbs follow the rules of their group; the irregular ones are written out below. The first
 * person singular is never asked: "j'" in front of a vowel would give the answer away.
 */
class ConjugationGenerator(private val random: Random = Random.Default) {

    /** A question for [grade], or null where the school has not begun with conjugation yet. */
    fun next(grade: Grade): Question? {
        val (tense, verbs) = PROGRAMME[grade]?.random(random) ?: return null
        val verb = verbs.random(random)
        val subject = SUBJECTS.random(random)
        val table = verb.forms(tense)
        val right = table[subject.person]

        val wrong = LinkedHashSet<String>()
        verb.slips[tense]?.takeIf { (person, _) -> person == subject.person }?.let { (_, slip) -> wrong += slip }
        wrong += table.filterIndexed { person, _ -> person != JE || tense != Tense.PASSE_COMPOSE }.shuffled(random)
        wrong += table[JE]
        wrong -= right
        if (wrong.size < 3) wrong += verb.forms(if (tense == Tense.PRESENT) Tense.IMPARFAIT else Tense.PRESENT) - right

        val choices = (wrong.take(3) + right).shuffled(random)
        return Question(
            id = "conj:${verb.infinitive}:$tense:${subject.person}",
            subject = Subject.FRENCH,
            prompt = "${tense.open(subject.text)} … ${verb.rest}. (${verb.infinitive}, ${tense.label})",
            choices = choices,
            answerIndex = choices.indexOf(right),
            explanation = PRONOUNS.indices.drop(1).joinToString(", ") { PRONOUNS[it] + " " + table[it] },
        )
    }

    private class Doer(val text: String, val person: Int)

    private companion object {
        const val JE = 0
        val PRONOUNS = listOf("je", "tu", "il", "nous", "vous", "ils")

        val SUBJECTS = listOf(
            Doer("tu", 1),
            Doer("Yassine", 2), Doer("mon père", 2), Doer("la maîtresse", 2),
            Doer("nous", 3), Doer("mon frère et moi", 3),
            Doer("vous", 4), Doer("toi et Sara", 4),
            Doer("les élèves", 5), Doer("Sara et Adam", 5), Doer("mes amis", 5),
        )

        val FIRST_GROUP = listOf(
            Verb("parler", "à voix basse"), Verb("jouer", "au ballon"), Verb("chanter", "une chanson"),
            Verb("regarder", "le tableau"), Verb("écouter", "une histoire"), Verb("dessiner", "une maison"),
            Verb("marcher", "sur le trottoir"), Verb("aider", "un voisin"),
        )
        val SPELLING = listOf(
            Verb("manger", "une pomme", slips = mapOf(Tense.PRESENT to (3 to "mangons"), Tense.IMPARFAIT to (2 to "mangait"))),
            Verb("nager", "à la piscine", slips = mapOf(Tense.PRESENT to (3 to "nagons"), Tense.IMPARFAIT to (2 to "nagait"))),
            Verb("commencer", "l'exercice", slips = mapOf(Tense.PRESENT to (3 to "commencons"))),
            Verb("lancer", "la balle", slips = mapOf(Tense.PRESENT to (3 to "lancons"))),
        )
        val SECOND_GROUP = listOf(Verb("finir", "le travail"), Verb("choisir", "un livre"), Verb("remplir", "la bouteille"))

        val ETRE = Verb(
            "être", "en classe",
            present = "suis es est sommes êtes sont", imparfait = "ét", futur = "ser", participle = "été",
            subjonctif = "sois sois soit soyons soyez soient",
        )
        val AVOIR = Verb(
            "avoir", "de la chance",
            present = "ai as a avons avez ont", imparfait = "av", futur = "aur", participle = "eu",
            subjonctif = "aie aies ait ayons ayez aient",
        )
        val ALLER = Verb(
            "aller", "à l'école",
            present = "vais vas va allons allez vont", imparfait = "all", futur = "ir", participle = null,
            subjonctif = "aille ailles aille allions alliez aillent",
            slips = mapOf(Tense.PRESENT to (5 to "allent")),
        )
        val FAIRE = Verb(
            "faire", "les devoirs",
            present = "fais fais fait faisons faites font", imparfait = "fais", futur = "fer", participle = "fait",
            subjonctif = "fasse fasses fasse fassions fassiez fassent",
            slips = mapOf(Tense.PRESENT to (4 to "faisez")),
        )
        val PRENDRE = Verb(
            "prendre", "le bus",
            present = "prends prends prend prenons prenez prennent", imparfait = "pren", futur = "prendr", participle = "pris",
            subjonctif = "prenne prennes prenne prenions preniez prennent",
        )
        val VENIR = Verb(
            "venir", "à la maison",
            present = "viens viens vient venons venez viennent", imparfait = "ven", futur = "viendr", participle = null,
            subjonctif = "vienne viennes vienne venions veniez viennent",
        )
        val POUVOIR = Verb(
            "pouvoir", "sortir",
            present = "peux peux peut pouvons pouvez peuvent", imparfait = "pouv", futur = "pourr", participle = "pu",
            subjonctif = "puisse puisses puisse puissions puissiez puissent",
        )
        val VOULOIR = Verb(
            "vouloir", "un jus",
            present = "veux veux veut voulons voulez veulent", imparfait = "voul", futur = "voudr", participle = "voulu",
            subjonctif = "veuille veuilles veuille voulions vouliez veuillent",
        )
        val VOIR = Verb(
            "voir", "la mer",
            present = "vois vois voit voyons voyez voient", imparfait = "voy", futur = "verr", participle = "vu",
            subjonctif = "voie voies voie voyions voyiez voient",
        )
        val DIRE = Verb(
            "dire", "la vérité",
            present = "dis dis dit disons dites disent", imparfait = "dis", futur = "dir", participle = "dit",
            subjonctif = "dise dises dise disions disiez disent",
            slips = mapOf(Tense.PRESENT to (4 to "disez")),
        )
        val ECRIRE = Verb(
            "écrire", "une lettre",
            present = "écris écris écrit écrivons écrivez écrivent", imparfait = "écriv", futur = "écrir", participle = "écrit",
            subjonctif = "écrive écrives écrive écrivions écriviez écrivent",
        )
        val THIRD_GROUP = listOf(PRENDRE, VENIR, POUVOIR, VOULOIR, VOIR, DIRE, ECRIRE)
        val IRREGULAR = listOf(ETRE, AVOIR, ALLER, FAIRE)

        /** What is asked in which year. Primaire starts with the present, collège ends with the subjunctive. */
        val PROGRAMME: Map<Grade, List<Pair<Tense, List<Verb>>>> = mapOf(
            Grade.P3 to listOf(Tense.PRESENT to FIRST_GROUP, Tense.PRESENT to listOf(ETRE, AVOIR)),
            Grade.P4 to listOf(Tense.PRESENT to SPELLING + SECOND_GROUP, Tense.PRESENT to IRREGULAR, Tense.FUTUR to FIRST_GROUP),
            Grade.P5 to listOf(
                Tense.FUTUR to IRREGULAR + FIRST_GROUP,
                Tense.IMPARFAIT to FIRST_GROUP + SPELLING,
                Tense.PASSE_COMPOSE to FIRST_GROUP,
            ),
            Grade.P6 to listOf(
                Tense.PRESENT to THIRD_GROUP,
                Tense.IMPARFAIT to SECOND_GROUP + IRREGULAR,
                Tense.PASSE_COMPOSE to SECOND_GROUP + listOf(FAIRE, PRENDRE, VOIR, DIRE, ECRIRE),
            ),
            Grade.C1 to listOf(Tense.PRESENT to THIRD_GROUP, Tense.FUTUR to THIRD_GROUP + IRREGULAR),
            Grade.C2 to listOf(Tense.CONDITIONNEL to THIRD_GROUP + IRREGULAR + SECOND_GROUP, Tense.IMPARFAIT to THIRD_GROUP),
            Grade.C3 to listOf(Tense.SUBJONCTIF to THIRD_GROUP + IRREGULAR, Tense.CONDITIONNEL to THIRD_GROUP),
        )
    }
}

internal enum class Tense(val label: String) {
    PRESENT("présent"),
    IMPARFAIT("imparfait"),
    FUTUR("futur simple"),
    PASSE_COMPOSE("passé composé"),
    CONDITIONNEL("conditionnel présent"),
    SUBJONCTIF("subjonctif présent");

    /** How a sentence in this tense begins: the subjunctive needs something to hang on. */
    fun open(subject: String): String =
        if (this == SUBJONCTIF) "Il faut que $subject" else subject.replaceFirstChar { it.uppercaseChar() }
}

/**
 * A verb and the end of a sentence it fits in. Verbs of the first two groups need nothing more; for the
 * others the forms or the stems are given. [slips] are mistakes that children really make, by person.
 */
internal class Verb(
    val infinitive: String,
    val rest: String,
    present: String? = null,
    private val imparfait: String? = null,
    private val futur: String? = null,
    private val participle: String? = regularParticiple(infinitive),
    subjonctif: String? = null,
    val slips: Map<Tense, Pair<Int, String>> = emptyMap(),
) {
    private val present = present?.split(' ')
    private val subjonctif = subjonctif?.split(' ')
    private val root = infinitive.dropLast(2)
    private val first = infinitive.endsWith("er")

    /** The six forms of [tense], from "je" to "ils". */
    fun forms(tense: Tense): List<String> = when (tense) {
        Tense.PRESENT -> present ?: if (first) firstGroupPresent() else ISS.map { root + it }
        Tense.IMPARFAIT -> imparfait?.let { stem -> PAST.map { stem + it } } ?: regularImparfait()
        Tense.FUTUR -> FUTURE.map { (futur ?: infinitive) + it }
        Tense.CONDITIONNEL -> PAST.map { (futur ?: infinitive) + it }
        Tense.PASSE_COMPOSE -> AUXILIARY.map { "$it ${requireNotNull(participle) { "$infinitive takes être" }}" }
        Tense.SUBJONCTIF -> requireNotNull(subjonctif) { "no subjunctive for $infinitive" }
    }

    private fun firstGroupPresent(): List<String> =
        listOf("e", "es", "e", "ons", "ez", "ent").map { ending -> soft(if (ending == "ons") ending else "") + ending }

    private fun regularImparfait(): List<String> =
        PAST.map { ending -> (if (first) soft(if (ending.startsWith("a")) ending else "") else root + "iss") + ending }

    /** g and c stay soft before a and o: nous mangeons, il commençait. */
    private fun soft(ending: String): String = when {
        ending.isEmpty() -> root
        root.endsWith("g") -> root + "e"
        root.endsWith("c") -> root.dropLast(1) + "ç"
        else -> root
    }

    private companion object {
        val ISS = listOf("is", "is", "it", "issons", "issez", "issent")
        val PAST = listOf("ais", "ais", "ait", "ions", "iez", "aient")
        val FUTURE = listOf("ai", "as", "a", "ons", "ez", "ont")
        val AUXILIARY = listOf("ai", "as", "a", "avons", "avez", "ont")
    }
}

private fun regularParticiple(infinitive: String) =
    if (infinitive.endsWith("er")) infinitive.dropLast(2) + "é" else infinitive.dropLast(1)

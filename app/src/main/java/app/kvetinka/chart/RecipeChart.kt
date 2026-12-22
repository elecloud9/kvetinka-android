// Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.
package app.kvetinka.chart

import java.text.Normalizer

/**
 * One box to the right of the ingredients. It covers [rowSpan] ingredient rows from [row] and
 * [colSpan] columns from [col]. [label] is null for an empty box (nothing happens to those yet).
 */
data class ChartCell(
    val row: Int,
    val rowSpan: Int,
    val col: Int,
    val colSpan: Int,
    val label: String? = null,
    /** Temperature and time, e.g. "350°F · 30 to 40 min". */
    val detail: String? = null,
    /** The method step (0-based) the box came from. */
    val step: Int = -1,
)

/** A full-width line above the ingredients: preheating, greasing the tin. */
data class ChartPrep(val text: String, val step: Int)

data class RecipeChart(
    val prep: List<ChartPrep>,
    /** Ingredient indexes from top to bottom, ordered so things combined together are neighbours. */
    val order: List<Int>,
    val cells: List<ChartCell>,
    val columns: Int,
)

/**
 * Works out a chart from the ingredients and method: which ingredients each step uses, and what
 * is joined to what. Reads English, Slovak and Czech with word rules, entirely on the phone. An
 * ingredient the method never names keeps its row with nothing next to it.
 */
object RecipeChartBuilder {

    private sealed class Node { abstract val leaves: List<Int> }
    private class Leaf(val index: Int) : Node() { override val leaves = listOf(index) }
    private class Op(val children: List<Node>, val label: String, val detail: String?, val step: Int, val kind: Kind, val weak: Boolean) : Node() {
        override val leaves = children.flatMap { it.leaves }
    }

    /** JOIN adds to what is already in the bowl; the others act on what they name. */
    private enum class Kind { JOIN, MIX, PREP, COOK, FINISH }
    private class Verb(val at: Int, val end: Int, val kind: Kind, val weak: Boolean, val label: String)

    fun build(ingredients: List<String>, steps: List<String>): RecipeChart = Builder(ingredients, steps).build()

    // ---- Words ---------------------------------------------------------------------------------

    /** Lower case without accents, and the same length as the input so positions still line up. */
    private fun plain(s: String): String {
        val b = StringBuilder(s.length)
        for (c in s) b.append(if (c == '\u00a0') ' ' else Normalizer.normalize(c.toString(), Normalizer.Form.NFD)[0].lowercaseChar())
        var out = b.toString()
        for (p in PHRASES) out = out.replace(p, p.replace(' ', '_'))
        return out
    }

    /** Two-word names whose parts mean something else on their own. */
    private val PHRASES = listOf(
        "baking powder", "baking soda", "peanut butter", "cream cheese", "sour cream", "coconut milk", "coconut oil",
        "cream of tartar", "kysla smotana", "kyslu smotanu", "kyslej smotany", "ice cream", "condensed milk",
        "air fry",
    )
    private val WORD = Regex("[a-z_]+")

    private fun set(s: String) = s.split(' ').filter { it.isNotBlank() }.toSet()

    private val STOP = set(
        "and the with for from into out off cup cups tbsp tbs tsp tablespoon tablespoons teaspoon teaspoons ounce ounces pound pounds lbs gram grams " +
            "litre litres liter liters pint pints quart stick sticks shot shots pinch dash handful clove cloves can cans tin tins jar pack packet package bunch sprig sprigs piece pieces slice slices " +
            "small medium large extra big heaped level about approx optional taste more less plus very strong fresh freshly brewed cold hot warm lukewarm room temperature " +
            "chopped diced sliced minced grated peeled crushed ground softened melted beaten sifted packed finely roughly thinly boneless skinless good quality " +
            "all purpose free range strong ripe your favourite favorite each half halves " +
            "polievkova polievkove cajova cajove lyzica lyzice lyzic lyzicka lyzicky hrnek hrncek hrnceky salka salky strucik struciky strucikov stroucek kus kusy kusov balicek balik stipka spetka podla chuti trochu " +
            "hladka hladkej polohruba polohrubej hruba hrubej velke male stredne cerstve cerstvy mleta mlety mleteho mletej",
    )
    /** Describes an ingredient but never names it alone: "white" is not the white sugar. */
    private val SOFT = set("white brown red green yellow black dark light plain self raising rising unsalted salted sweet dry dried whole wheat caster granulated powdered icing hershey powder sauce leaf leaves seed seeds fillet fillets biely hnedy cerveny cierny praskovy praskoveho krupicovy krystalovy")

    private val STAPLE = set("salt pepper oil water sol soli olej voda vody korenie")
    private val DRY = set("flour sugar cocoa salt baking_powder baking_soda cornstarch cornflour starch oats cinnamon yeast nutmeg bicarbonate muka muky cukor cukru kakao sol soli prasok skorica mouka mouky")
    private val SUGAR = set("sugar cukor cukru")
    private val WET = set("egg eggs milk buttermilk butter oil water vanilla yogurt yoghurt honey syrup cream sour_cream coffee juice vajcia vajec vajce mlieko mlieka maslo masla olej oleja voda vody")

    private val SLAVIC = Regex("[ľščťžýňôďěřůĽŠČŤŽÝŇÔĎĚŘŮ]")
    private val ENDINGS = listOf("iami", "ami", "och", "ach", "ovi", "ou", "om", "ov", "ia", "ie", "iu", "mi", "a", "e", "i", "o", "u", "y")

    // ---- Verbs ---------------------------------------------------------------------------------

    private class Rule(val regex: Regex, val kind: Kind, val weak: Boolean, val label: String? = null)

    private fun en(words: String, kind: Kind, weak: Boolean = false) = Rule(Regex("\\b(?:$words)\\b"), kind, weak)
    private fun sk(stems: String, kind: Kind, weak: Boolean = false) =
        Rule(Regex("\\b(?:$stems)[a-z]*?(?:me|te|t|m|j)\\b"), kind, weak)

    private val RULES = listOf(
        Rule(Regex("\\b(?:let|leave|allow|set aside)\\b[^,;]*?\\b(cool|rest|rise|prove|proof|stand|chill|simmer|sit|marinate|soak)\\b"), Kind.FINISH, false),
        Rule(Regex("\\bnech[a-z]*\\b[^,;]*?\\b(vychlad[a-z]*|(?:od)?poc[a-z]*|(?:vy)?kysn[a-z]*|odstat|stat|postat)\\b"), Kind.FINISH, false),
        en("(?:sift|sieve|stir|grate|crumble|squeeze) (?:over|through)", Kind.JOIN),
        Rule(Regex("\\bbring\\b[^,;]*?\\bto (?:a |the )?(?:gentle |rolling )?(boil|simmer)\\b"), Kind.COOK, false),
        en("(?:stir|fold|mix|beat|whisk|sift|rub|work|pour|blend|knead) in(?!to| a\\b| an\\b| the (?:bowl|pan|pot))", Kind.JOIN),
        en("fold|season|sprinkle|drizzle|scatter|garnish|brush|coat|stuff|fill|layer|top|cover|serve|incorporate|spread|dust|decorate|glaze", Kind.JOIN),
        en("add|pour|return|tip|spoon|put|place|transfer|flip|turn|arrange", Kind.JOIN, weak = true),
        en("combine", Kind.MIX, weak = true),
        en("mix|whisk|beat|stir|blend|cream|knead|toss|mash|puree|process|pulse|whip|sift|rub", Kind.MIX),
        en("melt|chop|slice|dice|mince|grate|peel|zest|crush|cut|drain|rinse|wash|soak|marinate|shred|crumble|trim|separate|soften|grind|dissolve|squeeze|halve|core", Kind.PREP),
        en("bake|roast|fry|air_fry|saute|simmer|boil|grill|broil|cook|steam|poach|sear|toast|braise|microwave|heat|warm|brown|reduce|caramelise|caramelize", Kind.COOK),
        en("cool|chill|refrigerate|freeze|rest|prove|proof|rise|set aside|shape|roll|form|divide|assemble", Kind.FINISH),
        sk("prida|primies|vmies|vmich|prilej|prilie|vlej|vlie|zalej|zalie|posyp|polej|polie|ochut|osol|okoren|zaprac|napln|potri|potrie", Kind.JOIN),
        sk("polozi|vloz|vlozi|nalej|nalie|hadz|preloz|presun|da(?=me|jte|t)", Kind.JOIN, weak = true),
        sk("zmies|vymies|premies|zamies|mies|smich|zamich|promich|vyslah|uslah|slah|rozslah|rozmix|mixu|vyprac|spoj|hniet|preos|prosej", Kind.MIX),
        sk("osup|oloup|olup|nastruh|nakraj|pokraj|narez|nasek|rozpust|roztop|umy|oceri|ocist|prelisu|rozdrv|namoc|sced", Kind.PREP),
        sk("pec|upec|zapec|opec|var|uvar|smaz|vypraz|opraz|osmaz|dus|podus|restu|zohre|zohrej|ohre|privedi", Kind.COOK),
        sk("nech|vychlad|chlad|odloz|podava|servir|vyval|rozval|vytvar|vykroj|rozdel|ozdob|tvaruj", Kind.FINISH),
    )

    /** These are nouns or adjectives as often as verbs, so what follows must look like a verb's object. */
    private val NEEDS_OBJECT = set("cream brown warm cool top season dust coat roast toast ground core process form set rest reduce")
    private val OBJECT = Regex("^\\s*(?:the|with|in|it|them|together|until|on|for|at|to|and|off|completely|both|over|each|well|to taste|generously|lightly|by|,|$)")
    private val NOT_A_VERB_AFTER = set("the a an over medium low high with of your each to for from on at moderate gentle until dry stand electric")

    private val PREHEAT = Regex("\\bpre-?heat|\\bheat (?:the |your |an )?oven|\\bturn (?:on )?the oven|\\b(?:predhre|vyhre|rozohre|rozehre|predehre)")
    private val TIN = "(?:tin|tins|pan|pans|tray|trays|sheet|sheets|dish|ramekins?|mould|mold|griddle|skillet|plech|plechu|form[auy])"
    private val GREASE = Regex("^(?:\\w+ly )?(?:grease|line|butter|flour|oil|vymast|vyloz|vymaz|vysteme)[a-z]*\\b.*\\b$TIN\\b")
    private val GREASE_SK = Regex("\\b(?:plech|form)[a-z]*\\b.*\\b(?:vymast|vyloz|vysyp|vymaz)|\\b(?:vymast|vyloz|vymaz)[a-z]*\\b.*\\b(?:plech|form)")
    private val HEAT_PAN = Regex("^(?:heat|warm|set|bring|place|put)\\s+(?:a|an|your|the)\\s+(?:[\\w-]+,?\\s+){0,5}?(?:pan|griddle|skillet|pot|wok|grill|saucepan|water|frying|rack)\\b")

    private val IN_IT = Regex("\\b(?:it|them|mixture|batter|dough|sauce|filling|cesto|cesta|cestom|zmes|zmesi|hmota|hmotu|hmoty|smes|testo|testa|ho|ju|ich)\\b")
    /** Something made earlier. Next to another group, it means the one made before it. */
    private val MADE = Regex("\\b(?:mixture|batter|dough|sauce|filling|dressing|marinade|glaze|icing|cesto|cesta|cestom|zmes|zmesou|omacka|omacku|omackou|plnka|plnku|plnkou)\\b")
    private val SIDE = Regex("\\b(?:sauce|filling|dressing|marinade|glaze|icing|omack[aou]+|plnk[aou]+)\\b")
    private val EVERYTHING = Regex("\\b(?:everything|all (?:of )?(?:the )?ingredients|vsetko|vsetky (?:suroviny|ingrediencie)|vsechno|vsechny suroviny)\\b")
    private val THE_REST = Regex("\\b(?:remaining|rest of the|other) ingredients\\b|\\b(?:zvysne|ostatne) (?:suroviny|ingrediencie)\\b")
    private val DRY_ONES = Regex("\\b(?:dry (?:ingredients|mixture|mix|ones)|such\\w* (?:suroviny|ingrediencie|zmes))\\b")
    private val WET_ONES = Regex("\\b(?:wet (?:ingredients|mixture|mix|ones)|(?:mokr|tekut)\\w* (?:suroviny|ingrediencie|zmes))\\b")
    private val BOTH = Regex("\\b(?:both|two) (?:mixtures|bowls|parts)\\b|\\bobe zmesi\\b")
    private val OWN_BOWL = Regex("\\b(?:in|into|to|with)(?: (?:the bowl of))? (?:a|an|another)(?: [\\w-]+){0,4}? (?:bowl|pan|saucepan|pot|jug|skillet|processor|blender|mixer)\\b|\\bmeanwhile\\b|\\b(?:v|vo|do) (?:druhej|inej|samostatnej|velkej|malej)?\\s?(?:mise|misy|miske|misky|hrnci|hrnca)\\b|\\bmedzitym\\b")
    private val PREPOSITION = Regex("\\b(?:in|into|with|to|s|so|do|na|v|vo)\\b")
    private val LEFTOVER = set("remaining rest extra more reserved another little zvysny zvysnu zvysok")
    private val ENDS_OBJECT = Regex("\\b(?:until|so that|while|when|kym|az|aby)\\b")
    private val SKIP_STEP = Regex("^\\W*(?:enjoy|remove|repeat|check|dobru chut|tip|note)\\b")
    private val JOINER = Regex("(?:,|;|\\band\\b|\\bthen\\b|\\ba\\b|\\bpotom\\b)(?:\\s*(?:and|then|a|potom)\\b)*\\s*")
    private val ADVERB = Regex("^(?:[a-z]+ly |again |ich |ju |ho |zmes |dobre )")

    private val TEMPERATURE = Regex("\\d{2,3}\\s*(?:°\\s*[CF]?|º\\s*[CF]?|(?:degrees\\s*)?[CF]\\b)(?:\\s*(?:\\(|/)\\s*\\d{2,3}\\s*°?\\s*[CF]\\)?)?")
    private val TIME = Regex("(?:\\d+(?:[.,]\\d+)?|\\d*[½¼¾])\\s*(?:(?:-|–|to|až)\\s*\\d+(?:[.,]\\d+)?\\s*)?(?:hours?|hrs?|minutes?|mins?|seconds?|secs?|hod[ií]n[auy]?|min[uú]t[auy]?)(?![\\p{L}])", RegexOption.IGNORE_CASE)
    private val SENTENCE = Regex("(?<=[.!?])\\s+(?=[\\p{Lu}\\d(])|[\\n\\r]+|(?<=;)\\s+")

    // ---- Building ------------------------------------------------------------------------------

    private class Name(val head: String, val words: Set<String>, val raw: Set<String>)

    private class Builder(private val ingredients: List<String>, private val steps: List<String>) {
        private val slavic = (ingredients + steps).any { SLAVIC.containsMatchIn(it) }
        private val names = ingredients.map { nameOf(it) }
        /** What each ingredient is part of now. */
        private val inside = arrayOfNulls<Node>(ingredients.size)
        private val prep = mutableListOf<ChartPrep>()
        private var current: Op? = null
        /** Groups in the order they were last touched, newest last. */
        private val recent = mutableListOf<Op>()

        fun build(): RecipeChart {
            steps.forEachIndexed { i, text -> readStep(i, text) }
            return layOut()
        }

        private fun stem(w: String): String {
            var s = w
            if (slavic) {
                ENDINGS.firstOrNull { s.endsWith(it) && s.length - it.length >= 3 }?.let { s = s.dropLast(it.length) }
                // Fleeting vowels: cukor and cukru, prášok and prášku, vajec and vajcia.
                if (s.length >= 5 && s[s.length - 2] in "oe" && s.last() in "krc") s = s.dropLast(2) + s.last()
                return s
            }
            return when {
                s.length > 4 && s.endsWith("ies") -> s.dropLast(3) + "y"
                s.endsWith("leaves") || s.endsWith("loaves") || s.endsWith("halves") -> s.dropLast(3) + "f"
                s.length > 4 && Regex("(?:oes|ches|shes|xes|sses)$").containsMatchIn(s) -> s.dropLast(2)
                s.length > 3 && s.endsWith("s") && !s.endsWith("ss") -> s.dropLast(1)
                else -> s
            }
        }

        private fun nameOf(line: String): Name {
            val whole = plain(line).replace(Regex("\\([^)]*\\)"), " ")
            val main = whole.split(Regex(",|\\bfor\\b|\\bto serve\\b|\\bplus\\b|\\bna posypanie\\b")).firstOrNull { part -> useful(part).isNotEmpty() } ?: whole
            val words = useful(main)
            val named = words.filter { it !in SOFT }
            // "250 g hladkej múky": in all three languages the thing itself usually comes last.
            val head = named.lastOrNull() ?: words.lastOrNull() ?: ""
            return Name(stem(head), words.map { stem(it) }.toSet(), words.toSet())
        }

        private fun useful(s: String) = WORD.findAll(s).map { it.value.trim('_') }.filter { it.length >= 3 && it !in STOP }.toList()

        private fun readStep(index: Int, text: String) {
            var did = false
            var start = 0
            val sentences = mutableListOf<String>()
            SENTENCE.findAll(text).forEach { m -> sentences += text.substring(start, m.range.first); start = m.range.last + 1 }
            sentences += text.substring(start)
            for (sentence in sentences) {
                var previous: Op? = null
                if (GREASE_SK.containsMatchIn(plain(sentence))) { addPrep(sentence, index); did = true; continue }
                for ((clause, p) in clauses(sentence.trim())) {
                    if (PREHEAT.containsMatchIn(p) || GREASE.containsMatchIn(p)) {
                        addPrep(clause, index); did = true; continue
                    }
                    val op = readClause(index, clause, p, previous)
                    if (op != null) { previous = op; did = true } else if (prep.lastOrNull()?.step == index) did = true
                }
            }
            // Never lose a step: one that can't be read still gets a box that opens it.
            val p = plain(text)
            if (!did && text.isNotBlank() && !SKIP_STEP.containsMatchIn(p)) {
                val named = mentions(p).mapNotNull { inside[it] ?: Leaf(it) }.distinct()
                val parts = named.ifEmpty { listOfNotNull(current) }
                if (parts.isEmpty()) addPrep(text.trim(), index) else join(parts, "step ${index + 1}", null, index, Kind.FINISH, false)
            }
        }

        private fun addPrep(text: String, step: Int) {
            val t = text.trim().trim(',', ';', '.', ' ')
            if (t.isNotEmpty()) prep += ChartPrep(t.replaceFirstChar { it.uppercase() }, step)
        }

        /** "Melt the butter and stir in the sugar" is two things to do. */
        private fun clauses(sentence: String): List<Pair<String, String>> {
            val p = plain(sentence)
            val cuts = mutableListOf(0 to 0)
            for (m in JOINER.findAll(p)) {
                val next = m.range.last + 1
                val rest = p.substring(next)
                val skip = ADVERB.find(rest)?.value?.length ?: 0
                val v = verbIn(p, next, sentence) ?: continue
                val startsWithVerb = v.at == next || v.at == next + skip
                val setup = PREHEAT.find(rest)?.range?.first == 0 || GREASE.containsMatchIn(rest)
                if (startsWithVerb || setup) cuts += m.range.first to next
            }
            return cuts.mapIndexed { i, (_, from) ->
                val to = cuts.getOrNull(i + 1)?.first ?: sentence.length
                if (from < to) sentence.substring(from, to) to p.substring(from, to) else "" to ""
            }.filter { it.first.isNotBlank() }
        }

        private fun verbIn(p: String, from: Int = 0, original: String = p): Verb? {
            var best: Verb? = null
            for (r in RULES) {
                var m = r.regex.find(p, from)
                while (m != null) {
                    val at = m.range.first
                    val before = WORD.findAll(p.substring(maxOf(0, at - 14), at)).lastOrNull()?.value
                    val g = m.groups[if (m.groupValues.size > 1) 1 else 0] ?: m.groups[0]!!
                    val word = g.value
                    val after = p.substring(m.range.last + 1)
                    val glued = (at > 0 && p[at - 1] == '-') || after.startsWith("-")
                    val noun = glued || (before in NOT_A_VERB_AFTER && !(slavic && before == "a")) || (word in NEEDS_OBJECT && !OBJECT.containsMatchIn(after))
                    if (!noun) {
                        if (best == null || at < best.at) {
                            best = Verb(at, m.range.last + 1, r.kind, r.weak, original.substring(g.range.first, g.range.last + 1).lowercase().replace('_', ' '))
                        }
                        break
                    }
                    m = m.next()
                }
            }
            return best
        }

        private fun readClause(step: Int, clause: String, p: String, previous: Op?): Op? {
            val verb = verbIn(p, 0, clause) ?: return null
            // "until the butter melts" describes the result, it doesn't add butter.
            val cut = ENDS_OBJECT.find(p, verb.end)?.range?.first ?: p.length
            val said = p.substring(0, cut)
            val found = mentions(said)
            val detail = detailOf(clause)
            if (found.isEmpty() && !IN_IT.containsMatchIn(said) && HEAT_PAN.containsMatchIn(said.substring(verb.at))) { addPrep(clause, step); return null }

            val parts = LinkedHashSet<Node>()
            found.forEach { parts += inside[it] ?: Leaf(it) }
            val unused = ingredients.indices.filter { inside[it] == null }
            var named = false
            if (EVERYTHING.containsMatchIn(said)) {
                unused.forEach { parts += Leaf(it) }; recent.forEach { parts += it }; named = true
            } else if (THE_REST.containsMatchIn(said)) unused.forEach { parts += Leaf(it) }
            if (BOTH.containsMatchIn(said)) { recent.takeLast(2).forEach { parts += it }; named = true }
            val dry = DRY_ONES.containsMatchIn(said)
            val wet = WET_ONES.containsMatchIn(said)
            if (dry) parts += kindOf(DRY, WET, unused)
            if (wet) parts += kindOf(WET, DRY, unused)
            named = named || (dry && wet)

            val live = previous?.takeIf { it in recent } ?: current
            val groups = parts.filterIsInstance<Op>()
            val fresh = parts.any { it is Leaf }
            val own = OWN_BOWL.containsMatchIn(said)
            val pointsBack = IN_IT.findAll(said).any { m ->
                // "the egg mixture" already named its group.
                val near = said.substring(0, m.range.first).trim().split(' ').takeLast(2).joinToString(" ")
                mentions(near).isEmpty() && !Regex("(?:dry|wet|such\\w*|mokr\\w*)$").containsMatchIn(near)
            }
            val firstNamed = positions(said).minOrNull() ?: Int.MAX_VALUE
            val preposition = PREPOSITION.find(said, verb.end)?.range?.first ?: Int.MAX_VALUE
            // "fry in the oil", "mix with the sugar": the thing being fried is what we already have.
            val indirect = fresh && groups.isEmpty() && preposition < firstNamed
            val addsToCurrent = when {
                named -> false
                parts.isEmpty() || pointsBack -> true
                own -> false
                verb.kind == Kind.JOIN -> groups.isEmpty() || (groups.size == 1 && !fresh)
                else -> indirect
            }
            val other = recent.lastOrNull { it !== live && it !in parts && it.leaves.size > 1 }
            // "Toss the pasta with the sauce", "pour over the sauce": two groups meet.
            if (pointsBack && live != null && live in parts && MADE.containsMatchIn(said)) other?.let { parts += it }
            else if (parts.isEmpty() && verb.kind == Kind.JOIN && SIDE.containsMatchIn(said)) other?.let { parts += it }
            if (addsToCurrent) live?.let { parts += it }
            if (parts.isEmpty()) { addPrep(clause, step); return null }
            return join(parts.toList(), verb.label, detail, step, verb.kind, verb.weak)
        }

        private fun kindOf(wanted: Set<String>, other: Set<String>, unused: List<Int>): Set<Node> {
            fun isOne(i: Int, s: Set<String>) = names[i].raw.any { it in s }
            // Sugar is creamed with butter as often as it's sifted with flour, so it doesn't decide.
            fun count(g: Op, s: Set<String>) = g.leaves.count { isOne(it, s) && !isOne(it, SUGAR) }
            val group = recent.filter { g -> count(g, wanted) > count(g, other) }
            if (group.isNotEmpty()) return setOf(group.last())
            return unused.filter { isOne(it, wanted) }.map { Leaf(it) }.toSet()
        }

        private fun join(parts: List<Node>, label: String, detail: String?, step: Int, kind: Kind, weak: Boolean): Op {
            // Leaves are made fresh each time, so compare them by ingredient.
            val unique = parts.distinctBy { if (it is Leaf) "l${it.index}" else "o${System.identityHashCode(it)}" }
            val only = unique.singleOrNull() as? Op
            val op = if (only != null && only.step == step && canMerge(only, kind, weak)) {
                // Same step, same things: "add the eggs and beat" is one box, not two.
                val text = when {
                    only.weak -> label
                    weak || only.label.split(", ").contains(label) -> only.label
                    else -> "${only.label}, $label"
                }
                val both = listOfNotNull(only.detail, detail).distinct().joinToString(" · ").ifEmpty { null }
                Op(only.children, text, both, step, if (weak) only.kind else kind, only.weak && weak)
            } else Op(unique.sortedBy { it.leaves.min() }, label, detail, step, kind, weak)
            recent.removeAll { g -> g === only || unique.any { it === g } }
            recent += op
            op.leaves.forEach { inside[it] = op }
            current = op
            return op
        }

        private fun canMerge(old: Op, kind: Kind, weak: Boolean) =
            old.weak || weak || old.kind == kind || (old.kind == Kind.JOIN && kind == Kind.MIX)

        private fun detailOf(clause: String): String? {
            val t = TEMPERATURE.find(clause)?.value?.trim()
            val m = TIME.find(clause)?.value?.trim()
                ?.replace(Regex("minutes?"), "min")?.replace(Regex("mins\\b"), "min")
            return listOfNotNull(t, m).joinToString(" · ").ifEmpty { null }
        }

        // ---- Finding ingredients in a sentence ------------------------------------------------

        private fun positions(p: String): List<Int> = WORD.findAll(p)
            .filter { w -> stem(w.value).let { s -> names.any { s in it.words } } && w.value !in SOFT && w.value !in STOP }
            .map { it.range.first }.toList()

        private fun mentions(p: String): List<Int> {
            val found = WORD.findAll(p).toList()
            val words = found.map { it.value }
            val stems = words.map { stem(it) }
            // Commas and "and" separate the names in a list: "tomato paste, tomatoes and stock".
            var part = 0
            val parts = found.mapIndexed { i, m ->
                val gap = if (i == 0) "" else p.substring(found[i - 1].range.last + 1, m.range.first)
                if (gap.any { it in ",;.:" } || m.value == "and" || m.value == "a") part++
                part
            }
            val out = LinkedHashSet<Int>()
            for (i in words.indices) {
                val w = stems[i]
                if (words[i] in STOP) continue
                val possible = names.indices.filter { n -> w in names[n].words && (w == names[n].head || words[i] !in SOFT) }
                if (possible.isEmpty()) continue
                val around = (maxOf(0, i - 2)..minOf(words.lastIndex, i + 1)).filter { parts[it] == parts[i] }.map { stems[it] }.toSet()
                // "brown sugar" beats "sugar"; the thing itself beats something made from it.
                fun score(n: Int) = names[n].words.count { it in around } * 2 + (if (names[n].head == w) 1 else 0) -
                    (if (names[n].head != w && names[n].head !in around) 2 else 0)
                val top = possible.maxOf { score(it) }
                val best = possible.filter { score(it) == top }
                val new = best.filter { inside[it] == null }
                val mixture = words.getOrNull(i + 1)?.let { it.startsWith("mix") || it.startsWith("zmes") } == true
                if (new.isNotEmpty() && !mixture) { out += new; continue }
                val leftover = (maxOf(0, i - 3) until i).any { words[it] in LEFTOVER }
                if (!mixture && (leftover || words[i] in STAPLE)) continue
                out += best.first()
            }
            return out.toList()
        }

        // ---- Laying it out --------------------------------------------------------------------

        private fun layOut(): RecipeChart {
            val roots = (recent.toList<Node>() + ingredients.indices.filter { inside[it] == null }.map { Leaf(it) })
                .sortedBy { it.leaves.min() }
            val columns = roots.maxOfOrNull { depth(it) } ?: 0
            val order = roots.flatMap { it.leaves }
            val rowOf = order.withIndex().associate { (row, i) -> i to row }
            val cells = mutableListOf<ChartCell>()

            fun blanks(children: List<Node>, upTo: Int) {
                // Neighbours that wait for the same thing share one empty box.
                var i = 0
                while (i < children.size) {
                    val from = depth(children[i])
                    var j = i
                    while (j + 1 < children.size && depth(children[j + 1]) == from) j++
                    if (from < upTo) cells += ChartCell(rowOf.getValue(children[i].leaves.first()), (i..j).sumOf { children[it].leaves.size }, from, upTo - from)
                    i = j + 1
                }
            }
            fun place(n: Node) {
                if (n !is Op) return
                val col = depth(n) - 1
                cells += ChartCell(rowOf.getValue(n.leaves.first()), n.leaves.size, col, 1, n.label, n.detail, n.step)
                blanks(n.children, col)
                n.children.forEach { place(it) }
            }
            roots.forEach { place(it) }
            blanks(roots, columns)
            return RecipeChart(prep, order, cells.sortedWith(compareBy({ it.row }, { it.col })), columns)
        }

        private fun depth(n: Node): Int = if (n is Op) 1 + n.children.maxOf { depth(it) } else 0
    }
}

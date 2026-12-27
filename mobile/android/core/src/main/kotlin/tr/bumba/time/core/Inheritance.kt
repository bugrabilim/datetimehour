package tr.bumba.time.core

/**
 * Miras paylaşımı (27 Aralık 2026, namaz rakip analizi A): klasik Sünni (Hanefî ile uyumlu) farz paylar ve asabe; yalnız eş,
 * oğul, kız, baba, anne, öz erkek ve kız kardeşler. Paylar toplamı 1'i aşarsa oranlı azaltma (avl), artarsa ve asabe yoksa
 * eş dışındaki pay sahiplerine geri verme (red); kimse almıyorsa kalan "listede olmayan yakınlara" yazılır.
 * Kesirler tam sayılarla tutulur. iOS'taki SaatCore Inheritance ile aynı kurallar.
 */
object Inheritance {
    data class Frac(val n: Long, val d: Long) {
        init { require(d > 0) }
        operator fun plus(o: Frac) = of(n * o.d + o.n * d, d * o.d)
        operator fun minus(o: Frac) = of(n * o.d - o.n * d, d * o.d)
        operator fun times(o: Frac) = of(n * o.n, d * o.d)
        operator fun div(o: Frac) = of(n * o.d, d * o.n)
        operator fun compareTo(o: Frac) = (n * o.d).compareTo(o.n * d)
        val value: Double get() = n.toDouble() / d
        override fun toString() = "$n/$d"
        companion object {
            fun of(n: Long, d: Long): Frac {
                val s = if (d < 0) -1 else 1
                val g = gcd(Math.abs(n), Math.abs(d)).coerceAtLeast(1)
                return Frac(s * n / g, s * d / g)
            }
            private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
            val ZERO = Frac(0, 1)
            val ONE = Frac(1, 1)
        }
    }

    enum class Heir { HUSBAND, WIVES, SONS, DAUGHTERS, FATHER, MOTHER, BROTHERS, SISTERS, REST }

    data class Input(
        val husband: Boolean = false, val wives: Int = 0, val sons: Int = 0, val daughters: Int = 0,
        val father: Boolean = false, val mother: Boolean = false, val brothers: Int = 0, val sisters: Int = 0,
    )

    /** Grup payı ve kişi sayısı; REST listede olmayan yakınlara kalan */
    data class Share(val heir: Heir, val count: Int, val share: Frac)
    data class Result(val shares: List<Share>, val awl: Boolean, val radd: Boolean, val siblingsBlocked: Boolean)

    fun compute(i: Input): Result {
        if (!i.husband && i.wives + i.sons + i.daughters + i.brothers + i.sisters == 0 && !i.father && !i.mother) return Result(emptyList(), false, false, false)
        val children = i.sons + i.daughters > 0
        val siblings = i.brothers + i.sisters
        val sibBlocked = siblings > 0 && (i.sons > 0 || i.father)
        val fard = LinkedHashMap<Heir, Frac>()
        val spouse: Heir? = when {
            i.husband -> { fard[Heir.HUSBAND] = if (children) Frac(1, 4) else Frac(1, 2); Heir.HUSBAND }
            i.wives > 0 -> { fard[Heir.WIVES] = if (children) Frac(1, 8) else Frac(1, 4); Heir.WIVES }
            else -> null
        }
        if (i.father && children) fard[Heir.FATHER] = Frac(1, 6)
        if (i.mother) fard[Heir.MOTHER] = when {
            children || siblings >= 2 -> Frac(1, 6)
            // Ömeriyyetân: eş, anne ve baba (çocuksuz): anne eşten kalanın üçte biri
            spouse != null && i.father -> (Frac.ONE - fard.getValue(spouse)) * Frac(1, 3)
            else -> Frac(1, 3)
        }
        if (i.sons == 0 && i.daughters > 0) fard[Heir.DAUGHTERS] = if (i.daughters == 1) Frac(1, 2) else Frac(2, 3)
        val sistersWithDaughters = !sibBlocked && i.brothers == 0 && i.sisters > 0 && i.daughters > 0
        if (!sibBlocked && i.brothers == 0 && i.sisters > 0 && i.daughters == 0) fard[Heir.SISTERS] = if (i.sisters == 1) Frac(1, 2) else Frac(2, 3)

        // Asabe sırası: oğullar (kızlarla 2'ye 1), baba, erkek kardeşler (kız kardeşlerle 2'ye 1), kızlarla birlikte kız kardeşler
        val asaba: List<Pair<Heir, Int>> = when {
            i.sons > 0 -> listOfNotNull(Heir.SONS to 2 * i.sons, if (i.daughters > 0) Heir.DAUGHTERS to i.daughters else null)
            i.father -> listOf(Heir.FATHER to 1)
            i.brothers > 0 -> listOfNotNull(Heir.BROTHERS to 2 * i.brothers, if (i.sisters > 0) Heir.SISTERS to i.sisters else null)
            sistersWithDaughters -> listOf(Heir.SISTERS to 1)
            else -> emptyList()
        }

        val total = fard.values.fold(Frac.ZERO) { a, b -> a + b }
        val out = LinkedHashMap<Heir, Frac>(fard)
        var awl = false
        var radd = false
        if (total > Frac.ONE) {
            awl = true
            for (k in out.keys.toList()) out[k] = out.getValue(k) / total
        } else {
            val rest = Frac.ONE - total
            if (rest > Frac.ZERO) {
                if (asaba.isNotEmpty()) {
                    val parts = asaba.sumOf { it.second }.toLong()
                    for ((h, p) in asaba) out[h] = (out[h] ?: Frac.ZERO) + rest * Frac(p.toLong(), parts)
                } else {
                    val others = fard.filterKeys { it != spouse }
                    val sum = others.values.fold(Frac.ZERO) { a, b -> a + b }
                    if (sum > Frac.ZERO) {
                        radd = true
                        for ((h, f) in others) out[h] = f + rest * (f / sum)
                    } else out[Heir.REST] = rest
                }
            }
        }
        fun count(h: Heir) = when (h) {
            Heir.WIVES -> i.wives; Heir.SONS -> i.sons; Heir.DAUGHTERS -> i.daughters
            Heir.BROTHERS -> i.brothers; Heir.SISTERS -> i.sisters; else -> 1
        }
        val order = Heir.entries
        return Result(out.entries.sortedBy { order.indexOf(it.key) }.map { Share(it.key, count(it.key), it.value) }, awl, radd, sibBlocked)
    }
}

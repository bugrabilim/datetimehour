package tr.bumba.time.core

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.Test
import tr.bumba.time.core.Inheritance.Frac
import tr.bumba.time.core.Inheritance.Heir
import tr.bumba.time.core.Inheritance.Input

/** Klasik feraiz örnekleri (iOS InheritanceTests ile aynı) */
class InheritanceTest {
    private fun shares(i: Input) = Inheritance.compute(i).shares.associate { it.heir to it.share.toString() }

    @Test fun classicCases() {
        assertEquals(mapOf(Heir.WIVES to "1/8", Heir.SONS to "7/8"), shares(Input(wives = 1, sons = 1)))
        // Ömeriyyetân
        assertEquals(mapOf(Heir.HUSBAND to "1/2", Heir.FATHER to "1/3", Heir.MOTHER to "1/6"), shares(Input(husband = true, father = true, mother = true)))
        assertEquals(mapOf(Heir.WIVES to "1/4", Heir.FATHER to "1/2", Heir.MOTHER to "1/4"), shares(Input(wives = 2, father = true, mother = true)))
        // Oğul ve kız 2'ye 1
        assertEquals(mapOf(Heir.SONS to "2/3", Heir.DAUGHTERS to "1/3"), shares(Input(sons = 1, daughters = 1)))
        // Baba kızla birlikte: farz 1/6 + kalan
        assertEquals(mapOf(Heir.DAUGHTERS to "1/2", Heir.FATHER to "1/2"), shares(Input(daughters = 1, father = true)))
        // Kızlarla birlikte kız kardeş asabe
        assertEquals(mapOf(Heir.DAUGHTERS to "2/3", Heir.SISTERS to "1/3"), shares(Input(daughters = 2, sisters = 1)))
        // Erkek ve kız kardeş 2'ye 1; iki kardeş anneyi 1/6'ya indirir
        assertEquals(mapOf(Heir.MOTHER to "1/6", Heir.BROTHERS to "5/9", Heir.SISTERS to "5/18"), shares(Input(mother = true, brothers = 1, sisters = 1)))
    }

    @Test fun awlRaddRest() {
        val awl = Inheritance.compute(Input(husband = true, sisters = 2))
        assertTrue(awl.awl)
        assertEquals(mapOf(Heir.HUSBAND to "3/7", Heir.SISTERS to "4/7"), awl.shares.associate { it.heir to it.share.toString() })
        val radd = Inheritance.compute(Input(wives = 1, daughters = 1, mother = true))
        assertTrue(radd.radd)
        assertEquals(mapOf(Heir.WIVES to "1/8", Heir.DAUGHTERS to "21/32", Heir.MOTHER to "7/32"), radd.shares.associate { it.heir to it.share.toString() })
        assertEquals(mapOf(Heir.HUSBAND to "1/2", Heir.REST to "1/2"), shares(Input(husband = true)))
        assertTrue(Inheritance.compute(Input()).shares.isEmpty())
        // Oğul kardeşleri düşürür
        val blocked = Inheritance.compute(Input(sons = 2, brothers = 3))
        assertTrue(blocked.siblingsBlocked)
        assertEquals(mapOf(Heir.SONS to "1/1"), blocked.shares.associate { it.heir to it.share.toString() })
        // Toplam her zaman 1
        for (i in listOf(Input(husband = true, mother = true, daughters = 2, father = true), Input(wives = 4, sons = 3, daughters = 5, mother = true)))
            assertEquals(Frac.ONE, Inheritance.compute(i).shares.fold(Frac.ZERO) { a, s -> a + s.share })
    }
}

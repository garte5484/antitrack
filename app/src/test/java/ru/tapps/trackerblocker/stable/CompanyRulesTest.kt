package ru.tapps.trackerblocker.stable

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Исключение компании из блокировки: домен относится к компании, если бренд
 * определился так же, как в статистике, а для неизвестных доменов совпадает
 * корневой лейбл.
 */
class CompanyRulesTest {

    @Test
    fun emptyListAllowsNothing() {
        assertFalse(CompanyRules.isAllowed("google.com", emptySet()))
    }

    @Test
    fun brandCompanyMatchesAllItsDomains() {
        val allowed = setOf("Google")
        assertTrue(CompanyRules.isAllowed("google.com", allowed))
        assertTrue(CompanyRules.isAllowed("firebaseinstallations.googleapis.com", allowed))
        assertFalse(CompanyRules.isAllowed("yandex.ru", allowed))
    }

    @Test
    fun yandexCompany() {
        val allowed = setOf("Яндекс")
        assertTrue(CompanyRules.isAllowed("an.yandex.ru", allowed))
        assertTrue(CompanyRules.isAllowed("mc.yandex.ru", allowed))
        assertFalse(CompanyRules.isAllowed("vk.com", allowed))
    }

    @Test
    fun doubleclickIsSeparateCompany() {
        // doubleclick.net в статистике — отдельная компания, а не «Google».
        val allowed = setOf("Google")
        assertFalse(CompanyRules.isAllowed("doubleclick.net", allowed))
        assertTrue(CompanyRules.isAllowed("doubleclick.net", setOf("DoubleClick (Google)")))
    }

    @Test
    fun unknownDomainUsesRootLabel() {
        assertTrue(CompanyRules.isAllowed("ads.example.com", setOf("example")))
        assertFalse(CompanyRules.isAllowed("ads.other.com", setOf("example")))
    }

    @Test
    fun rootLabelCompanyDoesNotMatchNeighbour() {
        assertFalse(CompanyRules.isAllowed("notexample.com", setOf("example")))
    }
}

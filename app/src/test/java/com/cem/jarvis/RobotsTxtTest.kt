package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotsTxtTest {
    @Test
    fun emptyRobotsAllowsEverything() {
        assertTrue(RobotsTxt.isAllowed("", "/kariyer"))
    }

    @Test
    fun disallowAllBlocks() {
        assertFalse(RobotsTxt.isAllowed("User-agent: *\nDisallow: /", "/kariyer"))
    }

    @Test
    fun emptyDisallowAllows() {
        assertTrue(RobotsTxt.isAllowed("User-agent: *\nDisallow:", "/kariyer"))
    }

    @Test
    fun prefixDisallowOnlyBlocksThatPath() {
        val r = "User-agent: *\nDisallow: /admin"
        assertFalse(RobotsTxt.isAllowed(r, "/admin/panel"))
        assertTrue(RobotsTxt.isAllowed(r, "/kariyer"))
    }

    @Test
    fun longestMatchWinsAndAllowWinsTie() {
        val r = "User-agent: *\nDisallow: /kariyer\nAllow: /kariyer/ilanlar"
        assertTrue(RobotsTxt.isAllowed(r, "/kariyer/ilanlar/1"))
        assertFalse(RobotsTxt.isAllowed(r, "/kariyer/gizli"))
    }

    @Test
    fun specificAgentGroupOverridesStar() {
        val r = "User-agent: *\nDisallow: /\n\nUser-agent: AriesJarvis\nAllow: /"
        assertTrue(RobotsTxt.isAllowed(r, "/kariyer"))
    }

    @Test
    fun otherAgentRulesDoNotApply() {
        val r = "User-agent: Googlebot\nDisallow: /"
        assertTrue(RobotsTxt.isAllowed(r, "/kariyer"))
    }

    @Test
    fun wildcardAndEndAnchor() {
        val r = "User-agent: *\nDisallow: /*.pdf$"
        assertFalse(RobotsTxt.isAllowed(r, "/dosya/a.pdf"))
        assertTrue(RobotsTxt.isAllowed(r, "/dosya/a.pdf.html"))
    }

    @Test
    fun commentsAndCaseAreIgnored() {
        val r = "# not\nUSER-AGENT: *  # herkes\nDISALLOW: /x # gizli"
        assertFalse(RobotsTxt.isAllowed(r, "/x/1"))
    }
}

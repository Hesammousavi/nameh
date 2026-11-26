package org.fossify.messages.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabsModelTest {

    private fun ids(state: TabsState) = state.tabs.map { it.id }

    @Test
    fun defaultsAreThePersonalServicesPromotionsAndAllTabs() {
        assertEquals(listOf("0", "1", "2", "3"), ids(TabsState()))
        assertEquals("1", TabsState().startTabId)
    }

    @Test
    fun addedTabsGetFreshIdsAndAreTrimmed() {
        val (first, a) = TabsEdit.add(TabsState(), "  Family  ")
        val (second, b) = TabsEdit.add(first, "Work")
        assertEquals("c1", a)
        assertEquals("c2", b)
        assertEquals("Family", second.find(a)?.title)
        assertEquals(listOf("0", "1", "2", "3", "c1", "c2"), ids(second))
    }

    @Test
    fun idsAreNotReusedAfterADelete() {
        val (one, a) = TabsEdit.add(TabsState(), "A")
        val two = TabsEdit.delete(one, a)
        val (_, b) = TabsEdit.add(two, "B")
        assertEquals("c2", b)
    }

    @Test
    fun renamingToBlankRestoresABuiltinNameButNotACustomOne() {
        val renamed = TabsEdit.rename(TabsState(), "1", "Mine")
        assertEquals("Mine", renamed.find("1")?.title)
        assertNull(TabsEdit.rename(renamed, "1", "  ").find("1")?.title)

        val (state, id) = TabsEdit.add(TabsState(), "Family")
        assertEquals("Family", TabsEdit.rename(state, id, "").find(id)?.title)
    }

    @Test
    fun reorderingFollowsTheGivenOrder() {
        val state = TabsState()
        assertEquals(listOf("1", "0", "2", "3"), ids(TabsEdit.reorder(state, listOf("1", "0", "2", "3"))))
        assertEquals(listOf("3", "2", "1", "0"), ids(TabsEdit.reorder(state, listOf("3", "2", "1", "0"))))
    }

    @Test
    fun reorderingKeepsATabTheListForgot() {
        val (state, id) = TabsEdit.add(TabsState(), "Family")
        assertEquals(listOf("3", "0", "1", "2", id), ids(TabsEdit.reorder(state, listOf("3", "0", "1", "2"))))
    }

    @Test
    fun anyTabButAllCanBeDeletedAndMembersGoWithIt() {
        assertEquals(ids(TabsState()), ids(TabsEdit.delete(TabsState(), "0")))
        assertEquals(listOf("0", "1", "3"), ids(TabsEdit.delete(TabsState(), "2")))

        val (state, id) = TabsEdit.add(TabsState(), "Family")
        val filled = TabsEdit.toggleStart(TabsEdit.addMembers(state, id, listOf(5L, 6L)), id)
        val deleted = TabsEdit.delete(filled, id)
        assertFalse(deleted.tabs.any { it.id == id })
        assertNull(deleted.members[id])
        assertEquals("1", deleted.startTabId)
    }

    @Test
    fun aDeletedBuiltinTabCanBeBroughtBackOnce() {
        val gone = TabsEdit.delete(TabsEdit.delete(TabsState(), "2"), "3")
        assertEquals(listOf("2", "3"), gone.removedBuiltins())
        val back = TabsEdit.restore(gone, "3")
        assertEquals(listOf("0", "1", "3"), ids(back))
        assertEquals(back, TabsEdit.restore(back, "3"))
        assertEquals(back, TabsEdit.restore(back, "c1"))
    }

    @Test
    fun deletingThePinnedTabFallsBackToPersonalOrAll() {
        val pinned = TabsEdit.toggleStart(TabsState(), "3")
        assertEquals("1", TabsEdit.delete(pinned, "3").startTabId)
        val noPersonal = TabsEdit.delete(TabsState(), "1")
        assertEquals("0", noPersonal.startTabId)
        assertEquals("0", TabsEdit.toggleStart(TabsEdit.toggleStart(noPersonal, "3"), "3").startTabId)
    }

    @Test
    fun membersAreAddedOnceAndRemoved() {
        val (state, id) = TabsEdit.add(TabsState(), "Family")
        val added = TabsEdit.addMembers(TabsEdit.addMembers(state, id, listOf(5L, 6L)), id, listOf(6L, 7L))
        assertEquals(listOf(5L, 6L, 7L), added.members[id])
        assertEquals(listOf(5L, 7L), TabsEdit.removeMembers(added, id, listOf(6L)).members[id])
        assertTrue(added.isMember(id, 7L))
    }

    @Test
    fun conversationsCannotBeAddedToBuiltinTabs() {
        assertTrue(TabsEdit.addMembers(TabsState(), "1", listOf(5L)).members.isEmpty())
    }

    @Test
    fun startTabIsTogglable() {
        val pinned = TabsEdit.toggleStart(TabsState(), "3")
        assertEquals("3", pinned.startTabId)
        assertEquals("1", TabsEdit.toggleStart(pinned, "3").startTabId)
    }

    @Test
    fun mutingACategoryTabSilencesItsConversations() {
        val muted = TabsEdit.toggleMute(TabsState(), TabsModel.PROMO)
        assertTrue(TabsModel.isMuted(muted, 1L, SmsCategory.PROMO))
        assertFalse(TabsModel.isMuted(muted, 1L, SmsCategory.PERSONAL))
    }

    @Test
    fun mutingACustomTabSilencesItsMembersWhateverTheirCategory() {
        val (state, id) = TabsEdit.add(TabsState(), "Family")
        val muted = TabsEdit.toggleMute(TabsEdit.addMembers(state, id, listOf(9L)), id)
        assertTrue(TabsModel.isMuted(muted, 9L, SmsCategory.PERSONAL))
        assertFalse(TabsModel.isMuted(muted, 10L, SmsCategory.PERSONAL))
    }

    @Test
    fun mutingAllDoesNotSilenceEverything() {
        val muted = TabsEdit.toggleMute(TabsState(), TabsModel.ALL)
        assertFalse(TabsModel.isMuted(muted, 1L, SmsCategory.PERSONAL))
    }

    @Test
    fun anUnknownCategoryCountsAsPersonal() {
        val muted = TabsEdit.toggleMute(TabsState(), TabsModel.PERSONAL)
        assertTrue(TabsModel.isMuted(muted, 1L, SmsCategory.UNKNOWN))
    }

    @Test
    fun savedStateComesBackTheSame() {
        val (state, id) = TabsEdit.add(TabsState(), "Family")
        val full = TabsEdit.toggleMute(TabsEdit.addMembers(TabsEdit.rename(state, "2", "Bills"), id, listOf(3L)), id)
        assertEquals(full, TabsModel.decode(TabsModel.encode(full)))
    }

    @Test
    fun brokenOrMissingStorageFallsBackToDefaults() {
        assertEquals(TabsState(), TabsModel.decode(null))
        assertEquals(TabsState(), TabsModel.decode(""))
        assertEquals(TabsState(), TabsModel.decode("{not json"))
    }

    @Test
    fun aStoredStateAlwaysKeepsAllButNotTabsTheUserRemoved() {
        val stored = TabsModel.encode(TabsState(tabs = listOf(TabDef("1"), TabDef("3")), startTabId = "zz"))
        val state = TabsModel.decode(stored)
        assertEquals(listOf("0", "1", "3"), ids(state))
        assertEquals("1", state.startTabId)
    }
}

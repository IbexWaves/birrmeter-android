package io.github.ibexwaves.birrmeter.session

import io.github.ibexwaves.birrmeter.data.SessionEntity
import io.github.ibexwaves.birrmeter.data.TransactionEntity
import io.github.ibexwaves.birrmeter.parser.TelebirrSmsParser
import io.github.ibexwaves.birrmeter.parser.TemplatePack
import io.github.ibexwaves.birrmeter.sms.InboxMessage
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Session rules run against an in-memory database. Times are small numbers for readability. */
class SessionManagerTest {
    private val dao = FakeSessionDao()
    private val inbox = FakeInbox()
    private var clock = 100_000L
    private val parser = TelebirrSmsParser(
        TemplatePack.fromJson(File("src/main/assets/templates/telebirr.json").readText())
    )
    private val manager = SessionManager(dao, parser, inbox, now = { clock })
    private val samples = JSONObject(File("src/test/resources/sms_samples.json").readText())

    /** The text of a positive sample, which is a credit of 250.00 with txId DAB1C2D3E4. */
    private fun sample(name: String): String {
        val arr = samples.getJSONArray("positive")
        for (i in 0 until arr.length()) {
            if (arr.getJSONObject(i).getString("name") == name) return arr.getJSONObject(i).getString("body")
        }
        error("No sample named $name")
    }

    private suspend fun finished(start: Long, end: Long) =
        dao.insertSession(SessionEntity(startedAt = start, endedAt = end, state = "FINISHED"))

    private suspend fun active(start: Long) =
        dao.insertSession(SessionEntity(startedAt = start, state = "ACTIVE"))

    private suspend fun pay(txId: String, session: Long, at: Long, direction: String = "CREDIT") {
        dao.insertTx(
            TransactionEntity(
                txId = txId, sessionId = session, direction = direction,
                type = if (direction == "CREDIT") "P2P_RECEIVED" else "P2P_SENT",
                amountCents = 10_000, feeCents = 0, vatCents = 0, balanceCents = 0,
                party = "Sample", smsTime = at, messageTime = null
            )
        )
    }

    private fun sessionOf(txId: String) = dao.txRows.getValue(txId).sessionId

    // Lifecycle

    @Test fun startReturnsTheActiveSessionWhenThereIsOne() = runBlocking<Unit> {
        val first = manager.start()
        assertEquals(first, manager.start())
        assertEquals(1, dao.sessionRows.size)
    }

    @Test fun finishWithoutPaymentsRemovesTheSession() = runBlocking<Unit> {
        val id = manager.start()
        assertFalse(manager.finish())
        assertNull(dao.sessionById(id))
    }

    @Test fun finishEndsTheSessionNow() = runBlocking<Unit> {
        val id = active(1_000)
        pay("A1", id, 2_000)
        pay("A2", id, 3_000)
        clock = 9_000
        assertTrue(manager.finish())
        val s = dao.sessionById(id)!!
        assertEquals("FINISHED", s.state)
        assertEquals(9_000L, s.endedAt)
    }

    @Test fun finishCanEndAtTheLastPayment() = runBlocking<Unit> {
        val id = active(1_000)
        pay("A1", id, 2_000)
        pay("A2", id, 3_000)
        clock = 9_000
        assertTrue(manager.finish(endAtLastPayment = true))
        assertEquals(3_000L, dao.sessionById(id)!!.endedAt)
    }

    // Receiving payments

    @Test fun ingestStoresAPaymentOnce() = runBlocking<Unit> {
        clock = 1_000
        manager.start()
        val body = sample("sample1")
        val tx = manager.ingest("127", body, 2_000)!!
        assertEquals("DAB1C2D3E4", tx.txId)
        assertEquals(25_000L, tx.amountCents)
        assertEquals("NOT_CHECKED", tx.verification)
        assertNull(manager.ingest("127", body, 2_000))
        assertEquals(1, dao.txRows.size)
    }

    @Test fun ingestIgnoresAMessageFromBeforeTheSession() = runBlocking<Unit> {
        clock = 5_000
        manager.start()
        assertNull(manager.ingest("127", sample("sample1"), 4_000))
        assertTrue(dao.txRows.isEmpty())
    }

    @Test fun ingestIgnoresAMessageWhenNoSessionIsActive() = runBlocking<Unit> {
        assertNull(manager.ingest("127", sample("sample1"), 2_000))
        assertTrue(dao.txRows.isEmpty())
    }

    @Test fun ingestIgnoresAMessageThatMatchesNoTemplate() = runBlocking<Unit> {
        clock = 1_000
        manager.start()
        assertNull(manager.ingest("127", "Hello there", 2_000))
        assertTrue(dao.txRows.isEmpty())
    }

    @Test fun ingestDropsAMessageFromAnotherSender() = runBlocking<Unit> {
        clock = 1_000
        manager.start()
        assertNull(manager.ingest("SOMEONE", sample("sample1"), 2_000))
        assertTrue(dao.txRows.isEmpty())
    }

    @Test fun balanceMatchingTheBaselineIsVerified() = runBlocking<Unit> {
        dao.insertSession(SessionEntity(startedAt = 1_000, state = "ACTIVE", baselineCents = 106_840))
        assertEquals("VERIFIED", manager.ingest("127", sample("sample1"), 2_000)!!.verification)
    }

    @Test fun balanceNotMatchingTheBaselineIsUnverified() = runBlocking<Unit> {
        dao.insertSession(SessionEntity(startedAt = 1_000, state = "ACTIVE", baselineCents = 100_000))
        assertEquals("UNVERIFIED", manager.ingest("127", sample("sample1"), 2_000)!!.verification)
    }

    @Test fun catchUpStoresInboxMessagesOnce() = runBlocking<Unit> {
        clock = 1_000
        manager.start()
        inbox.messages = listOf(InboxMessage(1, "127", sample("sample1"), 2_000))
        manager.catchUp()
        manager.catchUp()
        assertEquals(1, dao.txRows.size)
    }

    // Split

    @Test fun splitAtAPaymentMovesItAndTheNewerOnesToANewSession() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000); pay("b", id, 3_000); pay("c", id, 4_000)
        val undo = manager.splitHere(id, "b", newer = true)!!
        val created = undo.createdSessionId!!
        assertEquals(id, sessionOf("a"))
        assertEquals(created, sessionOf("b"))
        assertEquals(created, sessionOf("c"))
        assertEquals(3_000L, dao.sessionById(created)!!.startedAt)
        assertEquals(4_000L, dao.sessionById(created)!!.endedAt)
        assertEquals(2_000L, dao.sessionById(id)!!.endedAt)
    }

    @Test fun splitAtAPaymentCanMoveItAndTheOlderOnes() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000); pay("b", id, 3_000); pay("c", id, 4_000)
        val created = manager.splitHere(id, "b", newer = false)!!.createdSessionId!!
        assertEquals(created, sessionOf("a"))
        assertEquals(created, sessionOf("b"))
        assertEquals(id, sessionOf("c"))
        assertEquals(4_000L, dao.sessionById(id)!!.startedAt)
    }

    @Test fun splitUndoRestoresTheSession() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000); pay("b", id, 3_000); pay("c", id, 4_000)
        val undo = manager.splitHere(id, "b", newer = true)!!
        manager.undo(undo)
        assertEquals(setOf(id), dao.txRows.values.map { it.sessionId }.toSet())
        assertEquals(1, dao.sessionRows.size)
        assertEquals(1_000L, dao.sessionById(id)!!.startedAt)
        assertEquals(5_000L, dao.sessionById(id)!!.endedAt)
    }

    @Test fun splittingAnActiveSessionLetsTheNewerPartCarryOn() = runBlocking<Unit> {
        val id = active(1_000)
        pay("a", id, 2_000); pay("b", id, 3_000); pay("c", id, 4_000)
        val created = manager.splitHere(id, "b", newer = true)!!.createdSessionId!!
        assertEquals(created, dao.activeOnce()!!.id)
        assertNull(dao.sessionById(created)!!.endedAt)
        assertEquals("FINISHED", dao.sessionById(id)!!.state)
    }

    @Test fun splittingAnActiveSessionKeepsTheNewerPartActiveWhenOlderOnesMove() = runBlocking<Unit> {
        val id = active(1_000)
        pay("a", id, 2_000); pay("b", id, 3_000); pay("c", id, 4_000)
        val created = manager.splitHere(id, "b", newer = false)!!.createdSessionId!!
        assertEquals(id, dao.activeOnce()!!.id)
        assertEquals("FINISHED", dao.sessionById(created)!!.state)
    }

    @Test fun splitAtAnUnknownPaymentDoesNothing() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000)
        assertNull(manager.splitHere(id, "missing", newer = true))
        assertEquals(1, dao.sessionRows.size)
    }

    // Move

    @Test fun moveToANewSessionAndUndo() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000); pay("b", id, 3_000); pay("c", id, 4_000)
        val undo = manager.moveSelected(listOf("b"), null)
        val created = undo.createdSessionId!!
        assertEquals(created, sessionOf("b"))
        assertEquals(3_000L, dao.sessionById(created)!!.startedAt)
        assertEquals(3_000L, dao.sessionById(created)!!.endedAt)
        manager.undo(undo)
        assertEquals(id, sessionOf("b"))
        assertNull(dao.sessionById(created))
    }

    @Test fun moveToAnotherSessionRemovesAnEmptiedFinishedSession() = runBlocking<Unit> {
        val from = finished(1_000, 2_000)
        val to = finished(5_000, 6_000)
        pay("a", from, 1_500)
        pay("z", to, 5_500)
        manager.moveSelected(listOf("a"), to)
        assertEquals(to, sessionOf("a"))
        assertNull(dao.sessionById(from))
        assertEquals(1_500L, dao.sessionById(to)!!.startedAt)
    }

    @Test fun moveUndoBringsBackAnEmptiedSession() = runBlocking<Unit> {
        val from = finished(1_000, 2_000)
        val to = finished(5_000, 6_000)
        pay("a", from, 1_500)
        pay("z", to, 5_500)
        val undo = manager.moveSelected(listOf("a"), to)
        manager.undo(undo)
        assertEquals(from, sessionOf("a"))
        assertNotNull(dao.sessionById(from))
        assertEquals(5_000L, dao.sessionById(to)!!.startedAt)
    }

    @Test fun movingOutOfAnActiveSessionKeepsItActive() = runBlocking<Unit> {
        val from = active(1_000)
        val to = finished(5_000, 6_000)
        pay("a", from, 1_500)
        manager.moveSelected(listOf("a"), to)
        assertEquals(from, dao.activeOnce()!!.id)
    }

    // Merge

    @Test fun mergeMovesThePaymentsAndHidesTheEmptiedSession() = runBlocking<Unit> {
        val first = finished(1_000, 2_000)
        val second = finished(5_000, 6_000)
        pay("a", first, 1_500)
        pay("b", second, 5_500)
        manager.merge(second, first)
        assertEquals(first, sessionOf("b"))
        assertEquals(clock, dao.sessionById(second)!!.deletedAt)
        assertEquals(5_500L, dao.sessionById(first)!!.endedAt)
    }

    @Test fun mergeUndoRestoresBothSessions() = runBlocking<Unit> {
        val first = finished(1_000, 2_000)
        val second = finished(5_000, 6_000)
        pay("a", first, 1_500)
        pay("b", second, 5_500)
        val undo = manager.merge(second, first)
        manager.undo(undo)
        assertEquals(second, sessionOf("b"))
        assertNull(dao.sessionById(second)!!.deletedAt)
        assertEquals(2_000L, dao.sessionById(first)!!.endedAt)
    }

    // Exclude and remove

    @Test fun excludeAndUndo() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000)
        val undo = manager.setExcluded(listOf("a"), true)
        assertTrue(dao.txRows.getValue("a").excluded)
        manager.undo(undo)
        assertFalse(dao.txRows.getValue("a").excluded)
    }

    @Test fun removedPaymentIsNotStoredAgain() = runBlocking<Unit> {
        clock = 1_000
        manager.start()
        manager.ingest("127", sample("sample1"), 2_000)
        manager.removePayments(listOf("DAB1C2D3E4"))
        assertNull(manager.ingest("127", sample("sample1"), 2_000))
        assertTrue(dao.txRows.isEmpty())
    }

    @Test fun removeUndoRestoresThePaymentAndForgetsTheId() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000); pay("b", id, 3_000)
        val undo = manager.removePayments(listOf("a"))
        assertTrue(dao.isDeleted("a"))
        assertEquals(setOf("b"), dao.txRows.keys)
        manager.undo(undo)
        assertFalse(dao.isDeleted("a"))
        assertEquals(setOf("a", "b"), dao.txRows.keys)
    }

    @Test fun removingTheLastPaymentOfAFinishedSessionRemovesTheSession() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000)
        val undo = manager.removePayments(listOf("a"))
        assertNull(dao.sessionById(id))
        manager.undo(undo)
        assertNotNull(dao.sessionById(id))
        assertEquals(id, sessionOf("a"))
    }

    @Test fun removingTheLastPaymentOfAnActiveSessionKeepsTheSession() = runBlocking<Unit> {
        val id = active(1_000)
        pay("a", id, 2_000)
        manager.removePayments(listOf("a"))
        assertNotNull(dao.sessionById(id))
    }

    // Delete

    @Test fun deleteHidesTheSessionAndUndoShowsIt() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000)
        val undo = manager.deleteSession(id)
        assertNotNull(dao.sessionById(id)!!.deletedAt)
        manager.undo(undo)
        assertNull(dao.sessionById(id)!!.deletedAt)
    }

    @Test fun purgeRemovesADeletedSessionAndItsPayments() = runBlocking<Unit> {
        val id = finished(1_000, 5_000)
        pay("a", id, 2_000)
        manager.deleteSession(id)
        manager.purgeAllDeleted()
        assertNull(dao.sessionById(id))
        assertTrue(dao.txRows.isEmpty())
        assertTrue(dao.isDeleted("a"))
    }

    // Earlier payments

    @Test fun includeEarlierStoresEarlierMessagesAndUndoRemovesThem() = runBlocking<Unit> {
        val id = active(10_000)
        inbox.messages = listOf(InboxMessage(1, "127", sample("sample1"), 5_000))
        val (count, undo) = manager.includeEarlier(1_000)
        assertEquals(1, count)
        assertEquals(1_000L, dao.sessionById(id)!!.startedAt)
        assertEquals(id, sessionOf("DAB1C2D3E4"))
        manager.undo(undo!!)
        assertTrue(dao.txRows.isEmpty())
        assertEquals(10_000L, dao.sessionById(id)!!.startedAt)
    }

    @Test fun includeEarlierWithALaterTimeDoesNothing() = runBlocking<Unit> {
        active(10_000)
        val (count, undo) = manager.includeEarlier(20_000)
        assertEquals(0, count)
        assertNull(undo)
    }
}

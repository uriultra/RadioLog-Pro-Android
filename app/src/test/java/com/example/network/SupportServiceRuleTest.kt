package com.example.network

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SupportServiceRuleTest : FirestoreEmulatorTestBase() {

  @Test
  fun sendSupportTicket_validPayload_succeeds() = runBlocking {
    val supportService = SupportService(firestore)
    val result = withTimeout(DEFAULT_TIMEOUT_MS) {
      supportService.sendSupportTicket(
        email = "operator@example.com",
        subject = "Log Export Question",
        message = "Need help exporting my logbook.",
        appVersion = "1.0.91",
        osVersion = "14",
        deviceModel = "Pixel 8"
      )
    }
    assertTrue("Expected support ticket creation to succeed, but failed: ${result.exceptionOrNull()}", result.isSuccess)
    val ticketId = result.getOrThrow()
    assertTrue(ticketId.isNotBlank())
  }

  @Test
  fun readSupportTicket_unauthenticated_failsWithPermissionDenied() = runBlocking {
    auth.signOut()
    val supportService = SupportService(firestore)
    val ticketId = withTimeout(DEFAULT_TIMEOUT_MS) {
      supportService.sendSupportTicket(
        email = "operator@example.com",
        subject = "Private Ticket",
        message = "My private details",
        appVersion = "1.0.91",
        osVersion = "14",
        deviceModel = "Pixel 8"
      ).getOrThrow()
    }

    try {
      withTimeout(DEFAULT_TIMEOUT_MS) {
        firestore.collection("support_tickets").document(ticketId).get().await()
      }
      fail("Expected PERMISSION_DENIED when reading support ticket unauthenticated")
    } catch (e: Exception) {
      val fsEx = e.unwrapFirestoreException()
      assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }
  }

  @Test
  fun readSupportTicket_otherAuthenticatedUser_failsWithPermissionDenied() = runBlocking {
    val supportService = SupportService(firestore)
    val ticketId = withTimeout(DEFAULT_TIMEOUT_MS) {
      supportService.sendSupportTicket(
        email = "alice@example.com",
        subject = "Alice Ticket",
        message = "Alice message",
        appVersion = "1.0.91",
        osVersion = "14",
        deviceModel = "Pixel 8"
      ).getOrThrow()
    }

    signInTestUser("bob_${UUID.randomUUID()}@example.com")
    try {
      withTimeout(DEFAULT_TIMEOUT_MS) {
        firestore.collection("support_tickets").document(ticketId).get().await()
      }
      fail("Expected PERMISSION_DENIED when non-admin user reads another user's support ticket")
    } catch (e: Exception) {
      val fsEx = e.unwrapFirestoreException()
      assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }
  }

  private companion object {
    const val DEFAULT_TIMEOUT_MS = 5000L
  }
}

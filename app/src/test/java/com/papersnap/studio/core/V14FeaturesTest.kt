package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V14FeaturesTest {

    @Test
    fun securityLock_supportsFlexiblePinAndAlphanumericPasswords() {
        assertTrue(SecurityLock.isValidPin("1234"))
        assertTrue(SecurityLock.isValidPin("12345"))
        assertTrue(SecurityLock.isValidPin("123456"))
        assertFalse(SecurityLock.isValidPin("123"))
        assertFalse(SecurityLock.isValidPin("1234567"))
        assertFalse(SecurityLock.isValidPin("12ab"))

        assertTrue(SecurityLock.isValidPassword("Raman@1991"))
        assertTrue(SecurityLock.isValidPassword("abcd"))
        assertFalse(SecurityLock.isValidPassword("abc"))
        assertFalse(SecurityLock.isValidPassword("a".repeat(65)))

        assertTrue(SecurityLock.isValidSecret("987654", LockSecretType.PIN))
        assertFalse(SecurityLock.isValidSecret("pass!", LockSecretType.PIN))
        assertTrue(SecurityLock.isValidSecret("MyVault#2026", LockSecretType.PASSWORD))

        val pwHash = SecurityLock.hashSecret("MyVault#2026")
        assertTrue(SecurityLock.verifySecret("MyVault#2026", pwHash))
        assertFalse(SecurityLock.verifySecret("myvault#2026", pwHash))
        assertFalse(SecurityLock.verifySecret("", pwHash))
    }

    @Test
    fun lockSecretType_roundTripsAndDefaultsToPin() {
        assertEquals(LockSecretType.PIN, LockSecretType.fromWire("pin"))
        assertEquals(LockSecretType.PASSWORD, LockSecretType.fromWire("PASSWORD"))
        assertEquals(LockSecretType.PIN, LockSecretType.fromWire("unknown"))
        assertEquals(LockSecretType.PIN, LockSecretType.fromWire(null))
    }

    @Test
    fun documentLibraryCodec_roundTripsSeparateVaultAndAppLockSettings() {
        val appHash = SecurityLock.hashSecret("AppPass@1")
        val vaultHash = SecurityLock.hashSecret("739152")
        val settings = AppSettings(
            appLockEnabled = true,
            appPinHash = appHash,
            appLockSecretType = LockSecretType.PASSWORD,
            appPinLength = 4,
            useBiometricLock = true,
            useDeviceCredential = false,
            vaultSeparateLockEnabled = true,
            vaultSecretHash = vaultHash,
            vaultSecretType = LockSecretType.PIN,
            vaultPinLength = 6,
            vaultUseBiometric = false,
            vaultUseDeviceCredential = true
        )
        val encoded = DocumentLibraryCodec.encodeSettings(settings)
        val decoded = DocumentLibraryCodec.decodeSettings(encoded)

        assertTrue(decoded.appLockEnabled)
        assertEquals(LockSecretType.PASSWORD, decoded.appLockSecretType)
        assertTrue(SecurityLock.verifySecret("AppPass@1", decoded.appPinHash))

        assertTrue(decoded.vaultSeparateLockEnabled)
        assertEquals(LockSecretType.PIN, decoded.vaultSecretType)
        assertEquals(6, decoded.vaultPinLength)
        assertFalse(decoded.vaultUseBiometric)
        assertTrue(decoded.vaultUseDeviceCredential)
        assertTrue(SecurityLock.verifySecret("739152", decoded.vaultSecretHash))
    }

    @Test
    fun documentLibraryCodec_disablesSeparateVaultWhenNoSecretOrDeviceLockExists() {
        val json = """{"appLockEnabled":false,"vaultSeparateLockEnabled":true}"""
        val decoded = DocumentLibraryCodec.decodeSettings(json)
        assertFalse(decoded.vaultSeparateLockEnabled)
        assertEquals(LockSecretType.PIN, decoded.appLockSecretType)
        assertEquals(LockSecretType.PIN, decoded.vaultSecretType)
    }
}

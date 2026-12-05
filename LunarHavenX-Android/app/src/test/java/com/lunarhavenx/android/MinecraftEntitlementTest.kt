package com.lunarhavenx.android

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MinecraftEntitlementTest {
    @Test
    fun recognizesJavaGameEntitlement() {
        val response = JSONObject().put(
            "items",
            JSONArray().put(JSONObject().put("name", "game_minecraft"))
        )
        assertTrue(hasMinecraftJavaEntitlement(response))
    }

    @Test
    fun recognizesJavaProductEntitlement() {
        val response = JSONObject().put(
            "items",
            JSONArray().put(JSONObject().put("name", "product_minecraft"))
        )
        assertTrue(hasMinecraftJavaEntitlement(response))
    }

    @Test
    fun rejectsEmptyOrUnrelatedEntitlements() {
        assertFalse(hasMinecraftJavaEntitlement(JSONObject().put("items", JSONArray())))
        assertFalse(
            hasMinecraftJavaEntitlement(
                JSONObject().put("items", JSONArray().put(JSONObject().put("name", "other_product")))
            )
        )
        assertFalse(hasMinecraftJavaEntitlement(JSONObject()))
    }
}

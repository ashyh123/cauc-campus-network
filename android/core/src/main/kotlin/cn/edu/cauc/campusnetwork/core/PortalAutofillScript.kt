package cn.edu.cauc.campusnetwork.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object PortalAutofillScript {
    /**
     * Generates a self-contained JavaScript snippet that fills campus portal credentials and optionally submits once.
     * Uses JSON string encoding so quotes, backslashes, newlines, and Unicode passwords are safely escaped.
     */
    fun buildScript(
        username: String,
        password: String,
        autoSubmit: Boolean,
        sessionToken: String,
    ): String {
        val userLiteral = Json.encodeToString(username)
        val passLiteral = Json.encodeToString(password)
        val tokenLiteral = Json.encodeToString(sessionToken)

        return """
            (function() {
              try {
                var token = $tokenLiteral;
                if (window.__caucAutofillToken === token) {
                  return "ALREADY_SUBMITTED";
                }
                function isVisible(el) {
                  if (!el || el.disabled || el.readOnly) return false;
                  var style = window.getComputedStyle(el);
                  if (!style || style.display === "none" || style.visibility === "hidden") return false;
                  var rect = el.getBoundingClientRect();
                  return rect.width > 0 && rect.height > 0;
                }
                function setNativeValue(el, value) {
                  var proto = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "value");
                  if (proto && proto.set) {
                    proto.set.call(el, value);
                  } else {
                    el.value = value;
                  }
                  el.dispatchEvent(new Event("input", { bubbles: true }));
                  el.dispatchEvent(new Event("change", { bubbles: true }));
                  el.dispatchEvent(new Event("blur", { bubbles: true }));
                }
                var userSelectors = [
                  'input[name="DDDDD"]',
                  'input[name="username"]',
                  'input[name="user_account"]',
                  'input[name="account"]',
                  'input[id*="user" i]',
                  'input[id*="account" i]',
                  'input[type="text"]',
                  'input:not([type])'
                ];
                var passSelectors = [
                  'input[name="upass"]',
                  'input[name="user_password"]',
                  'input[name="password"]',
                  'input[type="password"]'
                ];
                var userEl = null;
                for (var i = 0; i < userSelectors.length; i++) {
                  var cand = document.querySelectorAll(userSelectors[i]);
                  for (var j = 0; j < cand.length; j++) {
                    if (isVisible(cand[j])) { userEl = cand[j]; break; }
                  }
                  if (userEl) break;
                }
                var passEl = null;
                for (var p = 0; p < passSelectors.length; p++) {
                  var pcand = document.querySelectorAll(passSelectors[p]);
                  for (var q = 0; q < pcand.length; q++) {
                    if (isVisible(pcand[q])) { passEl = pcand[q]; break; }
                  }
                  if (passEl) break;
                }
                if (!userEl || !passEl) {
                  return "FORM_NOT_FOUND";
                }
                setNativeValue(userEl, $userLiteral);
                setNativeValue(passEl, $passLiteral);
                window.__caucAutofillToken = token;
                if ($autoSubmit) {
                  var submitBtn = document.querySelector('input[name="0MKKey"], button[type="submit"], input[type="submit"], button[name="login"], input[name="login"], #loginBtn, .login-btn');
                  if (submitBtn && isVisible(submitBtn)) {
                    setTimeout(function() { submitBtn.click(); }, 120);
                  } else if (passEl.form) {
                    setTimeout(function() { passEl.form.submit(); }, 120);
                  } else {
                    return "FILLED";
                  }
                  return "SUBMITTED";
                }
                return "FILLED";
              } catch (e) {
                return "ERROR:" + String(e && e.message || e);
              }
            })();
        """.trimIndent()
    }
}

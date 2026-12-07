package com.inzenity.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class StagingMemberTest {
    private String evaluate(ActivityScenario<MainActivity> app, String script) throws Exception {
        ArrayBlockingQueue<String> result = new ArrayBlockingQueue<>(1);
        app.onActivity(activity -> activity.getBridge().getWebView().evaluateJavascript(script, result::offer));
        return result.poll(5, TimeUnit.SECONDS);
    }

    private void waitFor(ActivityScenario<MainActivity> app, String condition) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + 60000;
        while (SystemClock.elapsedRealtime() < deadline) {
            if ("true".equals(evaluate(app, condition))) return;
            SystemClock.sleep(250);
        }
        fail("WebView condition timed out: " + condition);
    }

    @Test
    public void packagedLoginUsesStaging() throws Exception {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            waitFor(app, "document.body && document.body.dataset.ready === 'true'");
            assertEquals("true", evaluate(app, "location.origin === 'https://localhost' && " +
                "memberApiOrigin() === 'https://app-stage.inzenity.id' && Capacitor.isNativePlatform()"));
            assertEquals("true", evaluate(app, "document.getElementById('loginForm').offsetHeight > 0"));
            evaluate(app, "document.getElementById('showRegisterButton').click()");
            assertEquals("true", evaluate(app, "document.getElementById('registerForm').offsetHeight > 0"));
            evaluate(app, "document.getElementById('backToLoginButton').click()");
            evaluate(app, "api('/api/health').then(v => window.qaHealthy = v.status === 'ok')");
            waitFor(app, "window.qaHealthy === true");
            evaluate(app, "document.getElementById('loginUsername').value = 'phase4c-unregistered-' + Date.now();" +
                "document.getElementById('loginPassword').value = 'invalid-test-value';" +
                "document.querySelector('#loginForm button').click()");
            waitFor(app, "document.getElementById('loginMessage').textContent === 'Invalid username or password'");
            assertTrue("A rejected login must leave the member signed out", "true".equals(
                evaluate(app, "sessionStorage.getItem('api_token') === null && !state.user")));
        }
    }
}

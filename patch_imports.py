import re

with open('app/src/main/java/com/example/billing/BillingManager.kt', 'r') as f:
    content = f.read()

target = """import kotlinx.coroutines.withContext"""
replacement = """import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/billing/BillingManager.kt', 'w') as f:
    f.write(content)

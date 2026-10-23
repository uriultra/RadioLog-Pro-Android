import re

with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'r') as f:
    lines = f.readlines()

# add import
lines.insert(2, "import kotlinx.coroutines.launch\n")

# remove extra } at end of PremiumUpgradeContent
# Let's find it. It should be line 308 or so.
with open('app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt', 'w') as f:
    for line in lines:
        f.write(line)

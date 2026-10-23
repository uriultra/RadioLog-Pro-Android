val b64File = file("release.jks.b64")
val b64Text = b64File.readText().trim()
val decodedBytes = java.util.Base64.getDecoder().decode(b64Text.replace("\n", ""))
file("test_decoded.jks").writeBytes(decodedBytes)

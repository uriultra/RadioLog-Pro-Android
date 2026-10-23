sed -i '292,395c\
        // RST\
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {\
            RstInput(\
                label = "RST Sent",\
                rstValue = currentQso.rstSent,\
                onValueChange = { viewModel.updateCurrentQso(rstSent = it) },\
                mode = currentQso.mode,\
                isError = currentQso.rstSent.isNotEmpty() && !isValidRstSent,\
                modifier = Modifier.weight(1f)\
            )\
            RstInput(\
                label = "RST Recv",\
                rstValue = currentQso.rstReceived,\
                onValueChange = { viewModel.updateCurrentQso(rstReceived = it) },\
                mode = currentQso.mode,\
                isError = currentQso.rstReceived.isNotEmpty() && !isValidRstRecv,\
                modifier = Modifier.weight(1f)\
            )\
        }' app/src/main/java/com/example/ui/screens/QsoEditScreen.kt

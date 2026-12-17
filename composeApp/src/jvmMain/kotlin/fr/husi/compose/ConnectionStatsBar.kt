package fr.husi.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.husi.bg.ServiceStatus
import fr.husi.compose.material3.Surface
import fr.husi.compose.material3.Text
import fr.husi.ktx.formatBytes
import fr.husi.ktx.readableUrlTestError
import fr.husi.resources.Res
import fr.husi.ui.URLTestStatus
import org.jetbrains.compose.resources.stringResource

/** A persistent connected-state status bar that also starts the active URL test when tapped. */
@Composable
fun ConnectionStatsBar(
    status: ServiceStatus,
    urlTestStatus: URLTestStatus,
    testUrl: String,
    onTestConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!status.state.connected) return

    Surface(
        onClick = onTestConnection,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                text = "▲ " + stringResource(
                    Res.string.connection_bar_speed,
                    (status.speed?.txRateProxy ?: 0L).formatBytes(),
                ),
            )
            Text(
                text = "▼ " + stringResource(
                    Res.string.connection_bar_speed,
                    (status.speed?.rxRateProxy ?: 0L).formatBytes(),
                ),
            )
            Text(
                text = when (urlTestStatus) {
                    URLTestStatus.Initial -> stringResource(Res.string.connection_bar_connected)
                    URLTestStatus.Testing -> stringResource(Res.string.connection_bar_testing)
                    is URLTestStatus.Success -> stringResource(
                        if (testUrl.startsWith("https://", ignoreCase = true)) {
                            Res.string.connection_bar_available
                        } else {
                            Res.string.connection_bar_available_http
                        },
                        urlTestStatus.delay,
                    )
                    is URLTestStatus.Exception -> {
                        val readableError = readableUrlTestError(urlTestStatus.message)
                        stringResource(
                            Res.string.connection_bar_error,
                            readableError?.let { stringResource(it) } ?: urlTestStatus.message,
                        )
                    }
                },
            )
        }
    }
}

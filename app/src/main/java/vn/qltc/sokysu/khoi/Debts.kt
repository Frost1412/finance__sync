package vn.qltc.sokysu.khoi

import androidx.compose.runtime.Composable
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Owed

@Composable
fun DebtsScreen(state: Snapshot, receive: (Owed) -> Unit, open: (String) -> Unit, back: () -> Unit) = Unit

@Composable
fun ReceiveForm(model: LedgerModel, who: Owed, close: () -> Unit) = Unit

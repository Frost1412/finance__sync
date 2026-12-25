package vn.qltc.sokysu.khoi

import androidx.compose.runtime.Composable
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.Saving

@Composable
fun SavingForm(model: LedgerModel, saving: Saving?, currency: String, close: () -> Unit) = Unit

@Composable
fun SavingMoveForm(model: LedgerModel, saving: Saving, close: () -> Unit) = Unit

package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler.Companion.EDIT_DELAY_SECONDS
import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

class IosElectricityPlanSyncScheduler(
    private val runner: IosBackgroundWorkRunner,
) : ElectricityPlanSyncScheduler {
    override fun schedule() {
        runner.enqueue(IosBackgroundWorkKind.ELECTRICITY_PLAN_SYNC, EDIT_DELAY_SECONDS)
    }

    override fun syncNow() {
        runner.enqueue(IosBackgroundWorkKind.ELECTRICITY_PLAN_SYNC)
    }

    override fun cancel() {
        runner.cancel(IosBackgroundWorkKind.ELECTRICITY_PLAN_SYNC)
    }
}

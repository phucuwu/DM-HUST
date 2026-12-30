import { setupWorker } from 'msw/browser'
import { handlers } from './handlers'
import { addNoticesDemo } from './notices'
import { addPaymentsDemo } from './payments'
import { addResidencyDemo } from './residency'
import { findAccount } from './state'

addResidencyDemo()
findAccount('an.nv213001@sis.hust.edu.vn')!.home!.room.state = 'ASSIGNED'
addNoticesDemo()
addPaymentsDemo()

export const worker = setupWorker(...handlers)

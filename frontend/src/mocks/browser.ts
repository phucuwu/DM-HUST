import { setupWorker } from 'msw/browser'
import { handlers } from './handlers'
import { addResidencyDemo } from './residency'
import { findAccount } from './state'

addResidencyDemo()
findAccount('an.nv213001@sis.hust.edu.vn')!.home!.room.state = 'ASSIGNED'

export const worker = setupWorker(...handlers)

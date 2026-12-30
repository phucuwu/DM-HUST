import { setupWorker } from 'msw/browser'
import { handlers } from './handlers'
import { addNoticesDemo } from './notices'
import { addResidencyDemo } from './residency'

addResidencyDemo()
addNoticesDemo()

export const worker = setupWorker(...handlers)

import { setupWorker } from 'msw/browser'
import { handlers } from './handlers'
import { addResidencyDemo } from './residency'

addResidencyDemo()

export const worker = setupWorker(...handlers)

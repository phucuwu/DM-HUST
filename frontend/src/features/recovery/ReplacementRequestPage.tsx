import { accountArea } from '../../shared/messages'
import { AuthCard } from '../../shared/ui/form'
import { requestReplacement } from './api'
import { EmailRequestForm } from './ForgotPasswordPage'

export function ReplacementRequestPage() {
  return (
    <AuthCard title={accountArea.recovery.replacementTitle} subtitle={accountArea.recovery.replacementSubtitle}>
      <EmailRequestForm send={requestReplacement} />
    </AuthCard>
  )
}

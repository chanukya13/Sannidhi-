// Sender headers are signals, not proof of authenticity. No links are opened.
// Stage 1: inspect structured hints; Stage 2: combine independent evidence.
const lower=s=>String(s || '').toLowerCase();
export function inspectNotification({sender='',text='',channel='SMS'}={}) {
  const s=lower(text);
  const structuredHeader=channel==='SMS' && /^[A-Z]{2}-[A-Z0-9]{6}(?:-[A-Z])?$/.test(String(sender).trim());
  const signals={
    kyc:/\bkyc\b|केवाईसी|కేవైసీ/i.test(s),
    credit:/credited|credit received|जमा|జమ/i.test(s),
    link:/https?:\/\/|www\.|\blink\b|लिंक|లింక్/i.test(s),
    urgency:/urgent|immediately|within \d+|blocked|suspend|final notice|तुरंत|వెంటనే/i.test(s),
    credentials:/verify|update|confirm|share|enter|submit|download|install|साझा|అప్‌డేట్/i.test(s),
    otp:/\botp\b|one[ -]time password|ओटीपी|ఓటీపీ/i.test(s),
    otpShare:/\b(?:share|send|forward|tell)\b.{0,35}\b(?:otp|code)\b/i.test(s) && !/do not (?:share|send)|never share/i.test(s),
    money:/₹\s*[\d,]+|rs\.?\s*[\d,]+|inr\s*[\d,]+/i.test(s)
  };
  const suspicious = signals.otpShare || (signals.kyc && (signals.link || signals.urgency || signals.credentials)) ||
    (signals.credit && signals.money && (signals.link || signals.credentials || signals.urgency)) ||
    (signals.link && signals.urgency && signals.credentials);
  return {structuredHeader,signals,suspicious};
}

export function verifyNotification(notification) {
  const evidence=inspectNotification(notification);
  const s=evidence.signals;
  const reasons=[];
  if(s.otpShare) reasons.push('Request to disclose a one-time code');
  if(s.kyc && (s.link||s.urgency||s.credentials)) reasons.push('KYC request combined with pressure or an action');
  if(s.credit&&s.money&&(s.link||s.credentials||s.urgency)) reasons.push('Credit claim with an unsafe action or pressure');
  if(s.link&&s.urgency&&s.credentials&&!s.kyc&&!s.credit) reasons.push('Link combined with pressure and a request for information');
  if(!evidence.structuredHeader && notification.channel==='SMS' && evidence.suspicious) reasons.push('Unrecognized SMS sender-header format');
  // Ordinary OTPs and normal credit messages are silent; an OTP is not proof
  // of authenticity, so messages asking the elder to disclose one still warn.
  const highRisk=evidence.suspicious;
  return {
    verdict:highRisk?'suspected_scam':'silent',
    reasons:highRisk?reasons:[],
    evidence,verification:'local evidence check'
  };
}

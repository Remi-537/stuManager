/** Launch the existing assistant without coupling business pages to its component instance. */
export const AI_ASSISTANT_EVENT = 'stu-manager:open-ai-assistant'
export function requestAiApplicationCheck(type: 'aid' | 'award', applicationId: number): void {
  window.dispatchEvent(new CustomEvent(AI_ASSISTANT_EVENT, {
    detail: { question: `请调用参评辅助核查工具核查当前${type === 'aid' ? '奖助学金' : '评奖评优'}申请。applicationType=${type}，applicationId=${applicationId}。请分别说明可核查事实、权限或数据限制，不作自动审批。` },
  }))
}

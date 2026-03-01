# GitHub 仓库保护规则说明

## 📋 概述

本文档说明如何配置GitHub Ruleset来保护`main`分支，防止未经授权的修改和覆盖。

## 🔒 保护规则配置

### 方法一：通过GitHub网页界面配置（推荐）

1. **访问仓库设置**
   - 打开GitHub仓库页面
   - 点击 `Settings` 标签
   - 在左侧菜单中找到 `Rules` → `Rulesets`

2. **创建新Ruleset**
   - 点击 `New ruleset` → `New branch ruleset`
   - 填写以下信息：
     - **Ruleset name**: `Protect main branch`
     - **Enforcement status**: `Active`

3. **配置目标分支**
   - 在 `Target branches` 部分
   - 点击 `Add target` → `Include by pattern`
   - 输入: `main`

4. **配置保护规则**
   
   **分支保护规则**：
   - ✅ **Restrict deletions**: 禁止删除分支
   - ✅ **Block force pushes**: 禁止强制推送
   - ✅ **Require linear history**: 要求线性提交历史
   - ✅ **Require signed commits**: 要求签名提交（可选）

   **Pull Request规则**：
   - ✅ **Require a pull request before merging**: 合并前需要PR
     - Required approvals: `1` (至少1个审核通过)
     - ✅ Dismiss stale reviews when new commits are pushed
     - ✅ Require review thread resolution

   **状态检查规则**（可选）：
   - ✅ **Require status checks to pass before merging**
     - 添加状态检查: `build`

5. **保存配置**
   - 点击 `Create` 保存规则

### 方法二：使用配置文件

本项目已包含配置文件 `.github/rulesets/main-protection.yml`，但GitHub目前不支持直接从文件加载Ruleset。您需要：

1. 参考上述方法一在GitHub网页界面配置
2. 或者使用GitHub API创建Ruleset

## 🛡️ 保护效果

配置完成后，以下操作将被限制：

### ❌ 禁止的操作
- 直接推送到`main`分支
- 强制推送到`main`分支
- 删除`main`分支
- 未经审核的PR合并

### ✅ 允许的操作
- 通过Pull Request提交更改
- 至少1人审核通过后合并PR
- 管理员可以绕过某些规则（可配置）

## 👥 团队协作流程

### 贡献者工作流程
1. 从`main`创建新分支
2. 在新分支上进行开发
3. 创建Pull Request
4. 等待审核
5. 审核通过后合并到`main`

### 审核者工作流程
1. 检查Pull Request的代码质量
2. 确保CI/CD测试通过
3. 提出修改建议或批准合并

## 🔧 管理员权限

仓库管理员可以：
- 绕过Pull Request要求
- 绕过审核要求
- 修改或删除Ruleset
- 强制推送（如果配置允许）

## 📚 相关文档

- [GitHub Rulesets官方文档](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets)
- [分支保护规则](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)

## ⚠️ 注意事项

1. **首次配置**：建议先在测试分支验证规则效果
2. **权限管理**：确保管理员有足够权限绕过规则
3. **团队沟通**：通知团队成员新的工作流程
4. **定期审查**：定期检查规则是否仍然适用

## 🎯 最佳实践

1. **代码审查**
   - 所有代码变更都应通过Pull Request
   - 至少1人审核通过
   - 检查代码质量和测试覆盖

2. **持续集成**
   - 配置CI/CD流水线
   - 确保测试通过才能合并
   - 自动化代码质量检查

3. **分支策略**
   - 使用功能分支开发新功能
   - 使用release分支准备发布
   - 使用hotfix分支修复紧急问题

## 📞 支持

如有问题，请：
1. 查阅GitHub官方文档
2. 联系仓库管理员
3. 在Issues中提问

---
name: sync-fork-upstream
description: Atualiza a master deste fork (asaasdev/Java_NFe) com as novidades do repositório oficial Samuel-Oliveira/Java_NFe, recriando os commits assinados e abrindo o PR. Use quando o usuário pedir para atualizar/sincronizar a lib, sync com o upstream ou "sync fork", já que o botão Sync fork do GitHub acusa conflito na master depois dos syncs assinados.
---

# Sync do fork com o repositório oficial

O fork exige commits assinados. Esta skill sincroniza via PR, recriando os commits do upstream com a assinatura de quem executa. O conteúdo final fica idêntico ao do upstream; autor, data de autoria, mensagem e merges são preservados. Só mudam o committer e a assinatura (e, portanto, os SHAs).

Como os SHAs mudam, a `master` do fork deixa de ser ancestral do upstream: depois do primeiro sync assinado ela fica sempre "à frente" (cópias assinadas e merge commits dos PRs de sync), e o botão **Sync fork** do GitHub passa a acusar conflito em dezenas de arquivos. Esses conflitos são artificiais (as mesmas mudanças aparecem duas vezes, com SHAs diferentes). **Não use o botão Sync fork nem "Discard commits"**: o descarte troca os commits assinados pelos originais sem assinatura e faz a `release` divergir da `master`, levando os mesmos conflitos para o merge na `release`.

## Pré-requisitos

- Assinatura de commits configurada (`user.signingkey`, `commit.gpgsign true`) e a chave cadastrada no GitHub como **Signing Key**, com e-mail verificado. Sem isso o PR não mostra "Verified".
- `gh` autenticado e acesso SSH ao GitHub (veja o passo 4).

## Passos

1. **Preparar remotes e verificar a divergência**
   ```
   git remote get-url upstream 2>/dev/null || git remote add upstream https://github.com/Samuel-Oliveira/Java_NFe.git
   git fetch upstream origin
   git rev-list --left-right --count origin/master...upstream/master
   ```
   O resultado é `<à frente> <atrás>`. Se o segundo número for 0, não há nada para sincronizar.

   O primeiro número maior que 0 é esperado depois de qualquer sync assinado: são as cópias assinadas e os merge commits dos PRs de sync, não conteúdo próprio. Quem confere se a `master` tem conteúdo próprio é o script do passo 2: ele compara a árvore da `master` com as versões do upstream e para com erro se não houver correspondência. Nesse caso, **pare e avise o usuário**.

2. **Recriar os commits assinados** numa branch nova, com nome datado:
   ```
   zsh .claude/skills/sync-fork-upstream/scripts/resign-upstream.zsh sync-assinado-$(date +%Y%m%d)
   ```
   Use `zsh`, não `bash`. Confira na saída: a diferença de conteúdo vs upstream deve ser vazia e todas as linhas de assinatura devem ser `G`.

   Os commits já sincronizados são reaproveitados; só os novos são recriados. Se a `master` tiver o merge commit do PR de sync anterior, o script avisa que vai criar um merge commit assinado: é o esperado e não muda o conteúdo.

   **Não use `git rebase`** para isso: ele não recria os merge commits que o upstream resolveu manualmente e dá conflito.

3. **Conferir** que a branch tem o mesmo conteúdo do upstream (tem que sair vazio):
   ```
   git diff --stat upstream/master sync-assinado-$(date +%Y%m%d)
   ```

4. **Publicar a branch.** Tente HTTPS e, se falhar com `without workflow scope` (o upstream altera `.github/workflows`), use SSH:
   ```
   git push -u git@github.com:asaasdev/Java_NFe.git sync-assinado-$(date +%Y%m%d)
   ```
   Alternativa: `gh auth refresh -s workflow`, que o usuário precisa rodar.

5. **Abrir o PR** para `master` com `gh pr create -R asaasdev/Java_NFe --base master`, título `Sync fork Java_NFe`. **Não use o template Asaas** nesse PR: escreva uma descrição curta dizendo que o PR foi aberto manualmente porque o Sync fork do GitHub acusa conflito na `master` depois dos syncs assinados, que não há alterações de código próprias do fork, e que o merge deve ser feito com "Create a merge commit".

6. **Verificar as assinaturas no GitHub:**
   ```
   gh api repos/asaasdev/Java_NFe/pulls/<N>/commits --paginate --jq '.[] | [.commit.verification.verified, .commit.verification.reason] | @tsv' | sort | uniq -c
   ```
   Todos devem ser `true valid`. Se não forem, a chave de assinatura provavelmente não está cadastrada como Signing Key.

7. **Merge:** deve ser feito pelo usuário na interface, com **"Create a merge commit"**. Squash e rebase recriam os commits e perdem a assinatura. Não faça o merge sem o usuário pedir.

## Observações

- Os SHAs da `master` do fork não batem com os do upstream, então o Sync fork do GitHub sempre vai mostrar a `master` à frente e com conflitos. Ignore o botão e use esta skill.
- Após cada sync, a próxima execução só recria os commits novos: o script reconhece os já sincronizados pela árvore, data de autoria e e-mail do autor.
- Se o repositório local estiver sujo, faça o trabalho num clone limpo.

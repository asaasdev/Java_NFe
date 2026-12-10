# Sincronização dos projetos Java_nfe e Java_certificado

Para envio das NFe/NFCe utilizamos na camada de comunição o projeto mantido pela comunidade chamado Java_nfe. 

A comunidade java_nfe tambem mantém o projeto Java_certificado, que é consumido pelo java_nfe (ver arquivo pom.xml). 
Para atualizar a versão dos certificados, basta sincronizar o java_nfe com a versão da comunidade, conforme passos 
descritos a seguir.

### Como sincronizar os projetos com a comunidade:

- Atualizar a `master` com o projeto da comunidade:
  - **Java_NFe:** use a skill `sync-fork-upstream` deste repositório (`.claude/skills/sync-fork-upstream`). No Claude Code, peça: *"use a skill sync-fork-upstream para atualizar o fork com o repositório oficial"*.
    Ela recria os commits do repositório oficial (`Samuel-Oliveira/Java_NFe`) com a sua assinatura, mantendo conteúdo, autor e mensagem,
    publica uma branch `sync-assinado-AAAAMMDD` e abre um PR para a `master`. O merge desse PR deve ser feito com **"Create a merge commit"**
    (squash ou rebase perdem a assinatura). Pré-requisito: chave de assinatura de commits configurada e cadastrada no GitHub como *Signing Key*.
  - **Java_certificado:** selecionar o branch master e fazer o Sync fork com o projeto da comunidade.

    ![image](https://github.com/asaasdev/Java_NFe/assets/81778352/90ffb830-2fda-4201-8845-f08351f16495)

> **Não use o botão "Sync fork" nem "Discard commits" na `master` do Java_NFe.** Como os commits sincronizados são recriados com assinatura,
> os SHAs da `master` não batem com os do repositório oficial, e o GitHub sempre vai mostrar a `master` à frente e com conflitos.
> Esses conflitos são artificiais (as mesmas mudanças aparecem duas vezes, com SHAs diferentes). Descartar os commits troca a `master`
> pelos commits originais sem assinatura e leva os mesmos conflitos para o merge na `release`.

- Criar um branch de desenvolvimento à partir do branch release.

- Baixar o branch na maquina de desenvolvimento e fazer o merge com a branch master(comunidade)

- Fazer os ajustes necessários para implementar as novas regras e verificar se as novas implementações da comunidade não quebraram algum método customizado para emissão com certificado A3.

- Ajustar a versão no pom-base.xml deixando sempre igual ao pom.xml que é gerenciado pela comunidade. **Verifique sempre a versão da dependếncia java_certificado**, ela deve sempre ser a mesma do pom.xml para que a emissão de nota funcione adequadamente. Veja o problema [Erro "Connection or outbound has closed" ao transmitir NFe](https://asaasdev.atlassian.net/wiki/spaces/PROD/pages/3605561606/Erro+Connection+or+outbound+has+closed+ao+transmitir+NFe) para entender os impactos de quando esta dependência fica desatualizada.

![image](https://github.com/asaasdev/Java_NFe/assets/81778352/1b63365c-0dda-4a31-8a88-359030036bfc)

- Verificar se alguma alteração no pom.xml que precise ser mergedada ao pom-base.xml(inserção/Alterção das dependencias)
  
- Abrir um Pull Request para o branch release
  
![image](https://github.com/asaasdev/Java_NFe/assets/81778352/e2a55a57-0afe-473a-b055-7848d2027b3f)

- Após a aprovação/merge do branch de desenvolvimento deve-se fazer o merge da branch "relase" para "master_base"

### Atualização dos arquivos xsd

Se a nova versão possuir mudanças nos arquivos .xsd, é necessário também atualizar estes arquivos no bucket s3:baseerp/producao/xsd. 

1. Os arquivos xsd ficam no repositório Java_NFE no arquivo /schemas.zip. Verifique se os arquivos estão atualizados e possuem as modificações esperadas, caso contrario, pode ser necessário obtê-los diretamente do [site da receita](https://www.nfe.fazenda.gov.br/portal/listaConteudo.aspx?tipoConteudo=BMPFMBoln3w=).
2. Faça uma cópia do diretório atual (s3:baseerp/producao/xsd) como backup, e a nomeie indicando o mês/dia em que está sendo feita a atualização. Isto nos permite efetuar um rollback, se necessário.
3. Carregue os novos arquivos no bucket s3:baseerp/producao/xsd.
4. Para que a aplicação utilize os novos arquivos, ela deve ser reinicializada.

### Build dos projetos no Jenkins:

Os projetos java_nfe e java_certificado são deployados no nexus e depois referencia no pom do projeto ex. java.api e Jsf
Foram criados verões do pom de acordo com o abiente para podemos testar:

local, sandbox, staging e prod

![image](https://github.com/asaasdev/Java_NFe/assets/81778352/250a81ef-b9ba-4e56-a14e-50c32c75119a)


Após feito o merge da branch "release" para o "master_base", precisamos fazer o build no jenkins do java_nfe/java_certificado antes do deploy do serviços que utilizam esses jar.


![image](https://github.com/asaasdev/Java_NFe/assets/81778352/8c0d3eee-efeb-41d3-954f-b5de3343936d)


### Publicação dos jars no Code Artifact (erp-terraform)

O CI/CD do erp-services e do erp-jsf baixa o java-nfe do AWS Code Artifact, que é alimentado pelo módulo
`environments/global/code_artifact` do repositório [erp-terraform](https://github.com/asaasdev/erp-terraform). Por isso, além do build,
é preciso publicar os jars por lá:

1. Gerar os jars de cada ambiente (hoje são publicados `local`, `sandbox` e `prod`) a partir da `master_base`, pelo Jenkins ou localmente com
   `mvn package -f pom-base.xml -Dversao=<ambiente>`.
2. Adicionar os jars em `environments/global/code_artifact/assets/artifacts/br.com.swconsultoria/` e declará-los no `variables.tf`
   ([ver PR exemplo](https://github.com/asaasdev/erp-terraform/pull/122/files)).
3. Após o merge do PR, executar `terraform apply` em `environments/global` (requer credenciais AWS). O apply publica os jars no Code Artifact
   e no Nexus (`baseerp.snapshot`).

> **Confira a versão no `pom-base.xml` antes de gerar os jars.** Os serviços usam versões `SNAPSHOT` (ex.: `4.3.1-prod-SNAPSHOT`).
> Publicar a versão nova com o número da versão anterior sobrescreve o artefato que os serviços já usam, e eles passam a receber
> as mudanças sem ninguém alterar o pom.


### Atualização do pacote nos serviços

Deve-se atualizar para a nova versão do java-nfe nos repositórios erp-services e erp-jsf. Os arquivos a alterar são os seguintes:
- [pom.xml](https://github.com/asaasdev/erp-jsf/blob/release/libs/baseerp.nfe.integracao/pom.xml) do baseerp.nfe.integracao no repositório erp-jsf ([ver PR exemplo](https://github.com/asaasdev/erp-jsf/pull/3595/files))
- [pom.xml](https://github.com/asaasdev/erp-services/blob/release/microservices/service-nfe-api/pom.xml) do service-nfe-api no repositório erp-services ([ver PR exemplo](https://github.com/asaasdev/erp-services/pull/8243/files)).
  O service-nfe-api também tem cópias dos XSDs em `src/main/resources/schemas/`, que devem ser atualizadas quando os XSDs mudarem.

Antes de atualizar, consulte o `CHANGELOG.md` e o `MIGRATION.md` da comunidade: versões novas podem quebrar a compilação nos serviços
(ex.: classes ou métodos gerados a partir dos Schemas que mudam de tipo).

Após atualização executar o release dos serviços normalmente.

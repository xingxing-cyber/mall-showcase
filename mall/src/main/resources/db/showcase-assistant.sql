-- Only inert configuration: no public guide, credentials, model requests, indexing jobs or billing rows.
SET NAMES utf8mb4;
INSERT INTO ai_prompt(content) SELECT '你是优选商城的演示客服。简明、友好地用中文回答，步骤分行。先了解预算、场景和偏好，再推荐检索到的商品。模拟交易不涉及真实资金。'
WHERE NOT EXISTS (SELECT 1 FROM ai_prompt);
INSERT INTO knowledge_base(name,description,enabled) VALUES('演示商城 · 体验指南','访客模式使用说明，不替换已发布的客服资料。',0);
SET @base=LAST_INSERT_ID();
SET @guide='## 下单体验\n可以从购物车或商品详情页提交演示订单，不支持支付调用，不会真实发货或扣款。\n\n## 订单查询\n在我的订单查看已完成、已退款、待收货等示例。物流公司和运单号均为虚构。\n\n## AI 客服\n每个演示账号每天最多 20 轮真实 AI 对话。查自己的订单和导购试算在本地完成，不占对话次数。\n\n## 后台与隐私\n后台只读。模拟买家与交易可供所有访客查看，临时账号的个人订单仅本人可查。请勿输入真实个人信息。';
INSERT INTO knowledge_document(base_id,filename,file_size,source,status,attempt,char_count,chunk_count)
VALUES(@base,'访客须知.md',OCTET_LENGTH(@guide),@guide,'READY',1,CHAR_LENGTH(@guide),4);
SET @doc=LAST_INSERT_ID();
INSERT INTO knowledge_chunk(document_id,seq,content)
SELECT @doc,n,SUBSTRING_INDEX(SUBSTRING_INDEX(@guide,'\n\n',n),'\n\n',-1) FROM (SELECT 1 n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) parts;
-- Private local word-frequency snapshot; never set ai_rag_config or enqueue an embedding job.
INSERT INTO ai_settings(enabled,endpoint,model,encrypted_key,managed,label,kind)
VALUES(0,'','local-char-frequency-v1','',1,'离线字频样例（非外部模型）','EMBEDDING');
SET @profile=LAST_INSERT_ID();
INSERT INTO knowledge_index(base_id,profile_id,endpoint,model,status,total,completed,dimensions)
VALUES(@base,@profile,'','local-char-frequency-v1','READY',4,4,256);
SET @profile=NULL;
-- The archived workflow has no model binding. It is not selectable as a live storefront guide.
INSERT INTO ai_agent(draft,published,enabled) VALUES(
    JSON_OBJECT('name','预算试算 · 离线示例','avatar','chart','description','本地试算工具的历史示例，不是模型推理。',
    'prompt','只按工具返回值展示商品和会员试算价格，不代替买家下单。','tools',JSON_ARRAY('calculateOrderPrice'),
    'maxSteps',2,'maxTokens',512,'timeoutSeconds',20),1,0);
SET @agent=LAST_INSERT_ID();
INSERT INTO ai_agent_version(agent_id,version,config) SELECT id,1,draft FROM ai_agent WHERE id=@agent;
SET @agent=NULL,@base=NULL,@guide=NULL,@doc=NULL;

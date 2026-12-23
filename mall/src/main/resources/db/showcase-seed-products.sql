SET NAMES utf8mb4;

-- 仅用于独立访客演示库。沿用原有 SPU、SKU 和两级分类，类型与功能取自 SKU 属性。
-- 保留旧版文案和图片作为升级条件，避免按编号直接覆盖其他商品。
SET @products = '[
{"id":1,"cat":11,"old":"智能手机 Pro","oldSub":"骁龙旗舰芯片 2K 屏","oldImg":"/upload/spu/phone.jpg","name":"智能手机 Pro","sub":"6.67 英寸 2K 直屏 · 120Hz 自适应刷新","detail":"适合看视频、修图和阅读小字。自适应刷新率会随画面变化，长时间阅读可切换护眼模式。","base":"/demo/phone-pro","price":3999},
{"id":2,"cat":13,"old":"无线降噪耳机","oldSub":"40dB 深度降噪 续航 30 小时","oldImg":"/upload/spu/earphone.jpg","name":"入耳式无线降噪耳机","sub":"40dB 主动降噪 · 含充电盒 30 小时","detail":"地铁通勤时可开启降噪，到站切换通透模式听广播。随盒提供三种尺寸的硅胶耳塞，选合适的尺寸才能贴合耳道。","base":"/demo/in-ear","price":499},
{"id":3,"cat":12,"old":"轻薄笔记本电脑","oldSub":"16G 内存 512G 固态","oldImg":"/upload/spu/laptop.jpg","name":"轻薄笔记本电脑","sub":"14 英寸 2.5K 屏 · 1.32kg 铝合金机身","detail":"适合带去会议室或咖啡馆办公。两个全功能 USB-C 接口均可充电，也可通过 HDMI 外接显示器。","base":"/demo/laptop-slim","price":5999},
{"id":4,"cat":11,"old":"智能手机 Lite","oldSub":"演示商品 · 轻巧机身，日常拍摄与通勤使用","oldImg":"/upload/spu/phone.jpg","name":"轻巧手机 Lite","sub":"6.1 英寸小屏 · 整机 169g","detail":"小尺寸机身适合单手打字、扫码和接听电话。主摄支持光学防抖，随手拍也能减少手抖造成的模糊。","base":"/demo/phone-lite","price":2799},
{"id":5,"cat":11,"old":"智能手机 Pro Max","oldSub":"演示商品 · 高刷大屏与长续航旗舰体验","oldImg":"/upload/spu/phone.jpg","name":"大屏手机 Pro Max","sub":"6.9 英寸 OLED · 立体声双扬声器","detail":"大屏适合追剧和横屏游戏。双扬声器分布在机身两端，横握时也能分辨左右声道。","base":"/demo/phone-max","price":4599},
{"id":6,"cat":11,"old":"折叠屏手机","oldSub":"演示商品 · 大屏办公与便携形态兼顾","oldImg":"/upload/spu/phone.jpg","name":"横向折叠屏手机","sub":"7.8 英寸内屏 · 双应用分屏","detail":"合上用外屏回消息，展开后可以一边开会一边看资料。支持悬停拍摄和跨窗口拖放图片。","base":"/demo/phone-fold","price":7999},
{"id":7,"cat":11,"old":"智能手机 青春版","oldSub":"演示商品 · 轻负担入门机型","oldImg":"/upload/spu/phone.jpg","name":"青春版自拍手机","sub":"3200 万像素前摄 · 广角合影","detail":"前摄可切换广角模式，适合多人合影。支持手势快门，手机架在桌上也可以自拍。","base":"/demo/phone-mint","price":1999},
{"id":8,"cat":12,"old":"轻薄办公本 Air","oldSub":"演示商品 · 轻薄便携，适合移动办公","oldImg":"/upload/spu/laptop.jpg","name":"轻薄办公本 Air","sub":"13.3 英寸雾面屏 · 整机 1.15kg","detail":"适合经常通勤的用户。雾面屏能减少窗边反光，65W USB-C 充电器方便随身携带。","base":"/demo/laptop-air","price":4299},
{"id":9,"cat":12,"old":"创作本 Pro","oldSub":"演示商品 · 高性能处理器与大内存","oldImg":"/upload/spu/laptop.jpg","name":"高色准创作本 Pro","sub":"16 英寸 2.8K OLED · 100% DCI-P3 色域","detail":"适合修图和视频剪辑。全尺寸 SD 读卡器可以直接导入相机素材，双风扇适合持续渲染。","base":"/demo/laptop-studio","price":8999},
{"id":10,"cat":12,"old":"学生轻薄本","oldSub":"演示商品 · 学习、网课与日常文档处理","oldImg":"/upload/spu/laptop.jpg","name":"学生轻薄笔记本","sub":"14 英寸护眼屏 · 双麦克风降噪","detail":"内置摄像头配物理遮挡滑盖，适合网课和视频讨论。轻巧机身方便在宿舍和教室之间携带。","base":"/demo/laptop-study","price":3299},
{"id":11,"cat":12,"old":"商务长续航笔记本","oldSub":"演示商品 · 多接口设计与全天续航","oldImg":"/upload/spu/laptop.jpg","name":"商务长续航笔记本","sub":"15.6 英寸屏 · 80Wh 电池","detail":"适合差旅和长时间会议。机身保留网口、HDMI 和数字小键盘，接投影仪或录入表格时更方便。","base":"/demo/laptop-business","price":5599},
{"id":12,"cat":13,"old":"半入耳降噪耳机","oldSub":"演示商品 · 轻巧佩戴，通勤降噪","oldImg":"/upload/spu/earphone.jpg","name":"半入耳降噪耳机","sub":"开放贴合不塞耳道 · 含充电盒 24 小时","detail":"没有深入耳道的硅胶塞，适合不习惯密闭感的用户。半入耳降噪表现受佩戴贴合度影响，侧重日常低频噪声。","base":"/demo/semi-ear","price":299},
{"id":13,"cat":13,"old":"头戴式无线耳机","oldSub":"演示商品 · 包耳佩戴与沉浸听感","oldImg":"/upload/spu/earphone.jpg","name":"头戴式无线耳机","sub":"包耳记忆棉耳垫 · 单次播放 40 小时","detail":"可伸缩头梁配合柔软包耳垫，长时间听歌时分散压力。支持 3.5mm 音频线，电量不足时可以有线收听。","base":"/demo/over-ear","price":699},
{"id":14,"cat":13,"old":"蓝牙运动耳机","oldSub":"演示商品 · 运动佩戴与防汗设计","oldImg":"/upload/spu/earphone.jpg","name":"运动耳挂耳机","sub":"开放式柔性耳挂 · IPX5 防水","detail":"柔性耳挂绕过耳廓，跑步时更稳。开放式设计便于听到周围声音，防汗防泼溅，不适用于游泳。","base":"/demo/sport-earbuds","price":199},
{"id":15,"cat":13,"old":"空间音频耳机","oldSub":"演示商品 · 多设备连接与空间音效","oldImg":"/upload/spu/earphone.jpg","name":"空间音频头戴耳机","sub":"动态头部追踪 · 双设备连接","detail":"配合支持空间音频的片源可体验环绕声场。使用蓝牙同时连接电脑和手机，来电时可以切换输入。","base":"/demo/spatial","price":999},
{"id":16,"cat":11,"old":"影像旗舰手机","oldSub":"演示商品 · 长焦影像与专业拍摄体验","oldImg":"/upload/spu/phone.jpg","name":"潜望长焦影像手机","sub":"5 倍光学变焦 · 光学防抖","detail":"适合拍摄远处建筑、舞台和人像。独立潜望长焦配合光学防抖，在光线充足时保留更多远景细节。","base":"/demo/phone-camera","price":6299},
{"id":17,"cat":11,"old":"大屏性能手机","oldSub":"演示商品 · 游戏性能与沉浸式大屏","oldImg":"/upload/spu/phone.jpg","name":"高刷游戏手机","sub":"144Hz 高刷屏 · 双肩键操控","detail":"横握时可将常用技能映射到肩键。大面积均热板帮助散热，高刷新率需要游戏本身支持。","base":"/demo/phone-play","price":3599},
{"id":18,"cat":11,"old":"长续航手机","oldSub":"演示商品 · 全天续航与轻薄机身","oldImg":"/upload/spu/phone.jpg","name":"长续航手机","sub":"7000mAh 电池 · 66W 快充","detail":"适合长时间导航、出差和户外拍摄。支持有线反向充电，出门可以给耳机盒应急补电。","base":"/demo/phone-endurance","price":2399},
{"id":19,"cat":12,"old":"游戏性能本","oldSub":"演示商品 · 独立显卡与高刷新屏幕","oldImg":"/upload/spu/laptop.jpg","name":"独显游戏笔记本","sub":"16 英寸 165Hz 屏 · 8GB 独立显存","detail":"适合高帧率游戏和三维建模。双风扇与后置出风口为持续负载散热，接入电源可切换性能模式。","base":"/demo/laptop-gaming","price":7499},
{"id":20,"cat":12,"old":"便携二合一本","oldSub":"演示商品 · 触控办公与灵活形态","oldImg":"/upload/spu/laptop.jpg","name":"翻转触控二合一本","sub":"13.5 英寸触控屏 · 360° 翻转转轴","detail":"可在笔记本、帐篷和平板形态之间切换。用随附手写笔批注文档，翻转支起后可以向对面展示方案。","base":"/demo/laptop-flip","price":4999},
{"id":21,"cat":12,"old":"入门办公本","oldSub":"演示商品 · 日常办公与学习高性价比选择","oldImg":"/upload/spu/laptop.jpg","name":"入门办公笔记本","sub":"15.6 英寸全高清屏 · 独立数字键盘","detail":"适合写文档、处理表格和浏览网页。需要同时运行多份大型表格时，建议选择 16G 内存规格。","base":"/demo/laptop-basic","price":2699},
{"id":22,"cat":13,"old":"真无线通话耳机","oldSub":"演示商品 · 清晰通话与小巧收纳","oldImg":"/upload/spu/earphone.jpg","name":"入耳式真无线通话耳机","sub":"每侧双麦克风 · 抗风噪拾音","detail":"短柄设计适合日常接打电话。通话降噪用于让对方听清你的声音，不等同于听音乐时的主动降噪。","base":"/demo/voice","price":259},
{"id":23,"cat":13,"old":"电竞低延迟耳机","oldSub":"演示商品 · 游戏低延迟与环境音效","oldImg":"/upload/spu/earphone.jpg","name":"低延迟电竞头戴耳机","sub":"2.4GHz 无线接收器 · 可拆卸麦克风","detail":"接入 USB 接收器可减少游戏声音延迟，组队时可使用指向性麦克风。拆下麦克风后也可切换蓝牙听歌。","base":"/demo/gaming-headset","price":399},
{"id":24,"cat":13,"old":"便携音箱","oldSub":"演示商品 · 蓝牙连接与户外播放","oldImg":"/upload/spu/earphone.jpg","name":"便携蓝牙音箱","sub":"双单元立体声 · 连续播放 12 小时","detail":"编织外壳搭配便携挂绳，适合露营或桌面听歌。两台同款音箱可以配对组成左右声道，使用时无需佩戴。","base":"/demo/speaker","price":329}
]';
SET @variants = '[
{"id":1,"spu":1,"sku":"黑色 8+256G","oldImg":"/upload/sku/p1-black.jpg","price":3999,"stock":100,"image":"/demo/phone-pro.svg","attrs":{"颜色":"黑色","内存":"8G","容量":"256G","类型":"直屏旗舰","主打功能":"高清显示","屏幕与影像":"6.67 英寸 2K 直屏","配置亮点":"120Hz 自适应刷新"}},
{"id":2,"spu":1,"sku":"白色 12+512G","oldImg":"/upload/sku/p1-white.jpg","price":4999,"stock":50,"image":"/demo/phone-pro-alt.svg","attrs":{"颜色":"白色","内存":"12G","容量":"512G","类型":"直屏旗舰","主打功能":"高清显示","屏幕与影像":"6.67 英寸 2K 直屏","配置亮点":"120Hz 自适应刷新"}},
{"id":3,"spu":2,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":499,"stock":200,"image":"/demo/in-ear.svg","attrs":{"颜色":"曜石黑","类型":"入耳式","主打功能":"主动降噪","设计":"40dB 主动降噪","配置亮点":"含充电盒 30 小时"}},
{"id":4,"spu":2,"sku":"珍珠白","oldImg":"/upload/sku/e1-white.jpg","price":499,"stock":150,"image":"/demo/in-ear-alt.svg","attrs":{"颜色":"珍珠白","类型":"入耳式","主打功能":"主动降噪","设计":"40dB 主动降噪","配置亮点":"含充电盒 30 小时"}},
{"id":5,"spu":3,"sku":"银灰色","oldImg":"/upload/sku/l1-gray.jpg","price":5999,"stock":30,"image":"/demo/laptop-slim.svg","attrs":{"颜色":"银灰色","内存":"16G","硬盘":"512G","类型":"轻薄本","主打功能":"移动办公","屏幕":"14 英寸 2.5K 屏","配置亮点":"1.32kg 铝合金机身"}},
{"id":6,"spu":3,"sku":"深空灰","oldImg":"/upload/sku/l1-dark.jpg","price":6499,"stock":20,"image":"/demo/laptop-slim-alt.svg","attrs":{"颜色":"深空灰","内存":"16G","硬盘":"1T","类型":"轻薄本","主打功能":"移动办公","屏幕":"14 英寸 2.5K 屏","配置亮点":"1.32kg 铝合金机身"}},
{"id":7,"spu":4,"sku":"曜石黑 256G","oldImg":"/upload/sku/p1-black.jpg","price":2799,"stock":80,"image":"/demo/phone-lite.svg","attrs":{"颜色":"曜石黑","容量":"256G","内存":"8G","类型":"轻薄直屏","主打功能":"轻便随身","屏幕与影像":"6.1 英寸小屏","配置亮点":"整机 169g"}},
{"id":8,"spu":4,"sku":"云雾白 256G","oldImg":"/upload/sku/p1-white.jpg","price":2799,"stock":65,"image":"/demo/phone-lite-alt.svg","attrs":{"颜色":"云雾白","容量":"256G","内存":"8G","类型":"轻薄直屏","主打功能":"轻便随身","屏幕与影像":"6.1 英寸小屏","配置亮点":"整机 169g"}},
{"id":9,"spu":5,"sku":"曜石黑 512G","oldImg":"/upload/sku/p1-black.jpg","price":4599,"stock":45,"image":"/demo/phone-max.svg","attrs":{"颜色":"曜石黑","容量":"512G","内存":"12G","类型":"直屏旗舰","主打功能":"影音娱乐","屏幕与影像":"6.9 英寸 OLED","配置亮点":"立体声双扬声器"}},
{"id":10,"spu":5,"sku":"星河银 512G","oldImg":"/upload/sku/p1-white.jpg","price":4699,"stock":38,"image":"/demo/phone-max-alt.svg","attrs":{"颜色":"星河银","容量":"512G","内存":"12G","类型":"直屏旗舰","主打功能":"影音娱乐","屏幕与影像":"6.9 英寸 OLED","配置亮点":"立体声双扬声器"}},
{"id":11,"spu":6,"sku":"曜石黑 512G","oldImg":"/upload/sku/p1-black.jpg","price":7999,"stock":24,"image":"/demo/phone-fold.svg","attrs":{"颜色":"曜石黑","容量":"512G","内存":"16G","类型":"折叠屏","主打功能":"分屏办公","屏幕与影像":"7.8 英寸内屏","配置亮点":"双应用分屏"}},
{"id":12,"spu":6,"sku":"月光银 512G","oldImg":"/upload/sku/p1-white.jpg","price":8199,"stock":20,"image":"/demo/phone-fold-alt.svg","attrs":{"颜色":"月光银","容量":"512G","内存":"16G","类型":"折叠屏","主打功能":"分屏办公","屏幕与影像":"7.8 英寸内屏","配置亮点":"双应用分屏"}},
{"id":13,"spu":7,"sku":"薄荷绿 128G","oldImg":"/upload/sku/p1-black.jpg","price":1999,"stock":100,"image":"/demo/phone-mint.svg","attrs":{"颜色":"薄荷绿","容量":"128G","内存":"6G","类型":"轻薄直屏","主打功能":"自拍人像","屏幕与影像":"3200 万像素前摄","配置亮点":"广角合影"}},
{"id":14,"spu":7,"sku":"云雾白 128G","oldImg":"/upload/sku/p1-white.jpg","price":1999,"stock":90,"image":"/demo/phone-mint-alt.svg","attrs":{"颜色":"云雾白","容量":"128G","内存":"6G","类型":"轻薄直屏","主打功能":"自拍人像","屏幕与影像":"3200 万像素前摄","配置亮点":"广角合影"}},
{"id":15,"spu":8,"sku":"银灰色 16G+512G","oldImg":"/upload/sku/l1-gray.jpg","price":4299,"stock":50,"image":"/demo/laptop-air.svg","attrs":{"颜色":"银灰色","内存":"16G","硬盘":"512G","类型":"轻薄本","主打功能":"移动办公","屏幕":"13.3 英寸雾面屏","配置亮点":"整机 1.15kg"}},
{"id":16,"spu":8,"sku":"深空灰 16G+1T","oldImg":"/upload/sku/l1-dark.jpg","price":4799,"stock":35,"image":"/demo/laptop-air-alt.svg","attrs":{"颜色":"深空灰","内存":"16G","硬盘":"1T","类型":"轻薄本","主打功能":"移动办公","屏幕":"13.3 英寸雾面屏","配置亮点":"整机 1.15kg"}},
{"id":17,"spu":9,"sku":"深空灰 32G+1T","oldImg":"/upload/sku/l1-dark.jpg","price":8999,"stock":20,"image":"/demo/laptop-studio.svg","attrs":{"颜色":"深空灰","内存":"32G","硬盘":"1T","类型":"创作本","主打功能":"设计剪辑","屏幕":"16 英寸 2.8K OLED","配置亮点":"100% DCI-P3 色域"}},
{"id":18,"spu":9,"sku":"银灰色 32G+1T","oldImg":"/upload/sku/l1-gray.jpg","price":9199,"stock":18,"image":"/demo/laptop-studio-alt.svg","attrs":{"颜色":"银灰色","内存":"32G","硬盘":"1T","类型":"创作本","主打功能":"设计剪辑","屏幕":"16 英寸 2.8K OLED","配置亮点":"100% DCI-P3 色域"}},
{"id":19,"spu":10,"sku":"银灰色 16G+512G","oldImg":"/upload/sku/l1-gray.jpg","price":3299,"stock":65,"image":"/demo/laptop-study.svg","attrs":{"颜色":"银灰色","内存":"16G","硬盘":"512G","类型":"轻薄本","主打功能":"网课学习","屏幕":"14 英寸护眼屏","配置亮点":"双麦克风降噪"}},
{"id":20,"spu":10,"sku":"雾蓝色 16G+512G","oldImg":"/upload/sku/l1-dark.jpg","price":3399,"stock":55,"image":"/demo/laptop-study-alt.svg","attrs":{"颜色":"雾蓝色","内存":"16G","硬盘":"512G","类型":"轻薄本","主打功能":"网课学习","屏幕":"14 英寸护眼屏","配置亮点":"双麦克风降噪"}},
{"id":21,"spu":11,"sku":"商务灰 16G+1T","oldImg":"/upload/sku/l1-dark.jpg","price":5599,"stock":32,"image":"/demo/laptop-business.svg","attrs":{"颜色":"商务灰","内存":"16G","硬盘":"1T","类型":"商务本","主打功能":"长续航","屏幕":"15.6 英寸屏","配置亮点":"80Wh 电池"}},
{"id":22,"spu":11,"sku":"银灰色 16G+1T","oldImg":"/upload/sku/l1-gray.jpg","price":5699,"stock":30,"image":"/demo/laptop-business-alt.svg","attrs":{"颜色":"银灰色","内存":"16G","硬盘":"1T","类型":"商务本","主打功能":"长续航","屏幕":"15.6 英寸屏","配置亮点":"80Wh 电池"}},
{"id":23,"spu":12,"sku":"象牙白","oldImg":"/upload/sku/e1-white.jpg","price":299,"stock":120,"image":"/demo/semi-ear.svg","attrs":{"颜色":"象牙白","类型":"半入耳式","主打功能":"主动降噪","设计":"开放贴合不塞耳道","配置亮点":"含充电盒 24 小时"}},
{"id":24,"spu":12,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":299,"stock":110,"image":"/demo/semi-ear-alt.svg","attrs":{"颜色":"曜石黑","类型":"半入耳式","主打功能":"主动降噪","设计":"开放贴合不塞耳道","配置亮点":"含充电盒 24 小时"}},
{"id":25,"spu":13,"sku":"奶油白","oldImg":"/upload/sku/e1-white.jpg","price":699,"stock":70,"image":"/demo/over-ear.svg","attrs":{"颜色":"奶油白","类型":"头戴式","主打功能":"长续航","设计":"包耳记忆棉耳垫","配置亮点":"单次播放 40 小时"}},
{"id":26,"spu":13,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":699,"stock":75,"image":"/demo/over-ear-alt.svg","attrs":{"颜色":"曜石黑","类型":"头戴式","主打功能":"长续航","设计":"包耳记忆棉耳垫","配置亮点":"单次播放 40 小时"}},
{"id":27,"spu":14,"sku":"珊瑚橙","oldImg":"/upload/sku/e1-white.jpg","price":199,"stock":140,"image":"/demo/sport-earbuds.svg","attrs":{"颜色":"珊瑚橙","类型":"耳挂式","主打功能":"运动防汗","设计":"开放式柔性耳挂","配置亮点":"IPX5 防水"}},
{"id":28,"spu":14,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":199,"stock":130,"image":"/demo/sport-earbuds-alt.svg","attrs":{"颜色":"曜石黑","类型":"耳挂式","主打功能":"运动防汗","设计":"开放式柔性耳挂","配置亮点":"IPX5 防水"}},
{"id":29,"spu":15,"sku":"珍珠白","oldImg":"/upload/sku/e1-white.jpg","price":999,"stock":48,"image":"/demo/spatial.svg","attrs":{"颜色":"珍珠白","类型":"头戴式","主打功能":"空间音频","设计":"动态头部追踪","配置亮点":"双设备连接"}},
{"id":30,"spu":15,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":999,"stock":52,"image":"/demo/spatial-alt.svg","attrs":{"颜色":"曜石黑","类型":"头戴式","主打功能":"空间音频","设计":"动态头部追踪","配置亮点":"双设备连接"}},
{"id":31,"spu":16,"sku":"曜石黑 256G","oldImg":"/upload/sku/p1-black.jpg","price":6299,"stock":28,"image":"/demo/phone-camera.svg","attrs":{"颜色":"曜石黑","容量":"256G","内存":"12G","类型":"影像旗舰","主打功能":"长焦摄影","屏幕与影像":"5 倍光学变焦","配置亮点":"光学防抖"}},
{"id":32,"spu":16,"sku":"冰川银 512G","oldImg":"/upload/sku/p1-white.jpg","price":6999,"stock":22,"image":"/demo/phone-camera-alt.svg","attrs":{"颜色":"冰川银","容量":"512G","内存":"12G","类型":"影像旗舰","主打功能":"长焦摄影","屏幕与影像":"5 倍光学变焦","配置亮点":"光学防抖"}},
{"id":33,"spu":17,"sku":"曜石黑 256G","oldImg":"/upload/sku/p1-black.jpg","price":3599,"stock":44,"image":"/demo/phone-play.svg","attrs":{"颜色":"曜石黑","容量":"256G","内存":"16G","类型":"游戏手机","主打功能":"高刷电竞","屏幕与影像":"144Hz 高刷屏","配置亮点":"双肩键操控"}},
{"id":34,"spu":17,"sku":"极光蓝 512G","oldImg":"/upload/sku/p1-white.jpg","price":3899,"stock":36,"image":"/demo/phone-play-alt.svg","attrs":{"颜色":"极光蓝","容量":"512G","内存":"16G","类型":"游戏手机","主打功能":"高刷电竞","屏幕与影像":"144Hz 高刷屏","配置亮点":"双肩键操控"}},
{"id":35,"spu":18,"sku":"雾灰色 256G","oldImg":"/upload/sku/p1-black.jpg","price":2399,"stock":70,"image":"/demo/phone-endurance.svg","attrs":{"颜色":"雾灰色","容量":"256G","内存":"8G","类型":"直屏手机","主打功能":"长续航","屏幕与影像":"7000mAh 电池","配置亮点":"66W 快充"}},
{"id":36,"spu":18,"sku":"云雾白 256G","oldImg":"/upload/sku/p1-white.jpg","price":2399,"stock":62,"image":"/demo/phone-endurance-alt.svg","attrs":{"颜色":"云雾白","容量":"256G","内存":"8G","类型":"直屏手机","主打功能":"长续航","屏幕与影像":"7000mAh 电池","配置亮点":"66W 快充"}},
{"id":37,"spu":19,"sku":"深空灰 16G+1T","oldImg":"/upload/sku/l1-dark.jpg","price":7499,"stock":26,"image":"/demo/laptop-gaming.svg","attrs":{"颜色":"深空灰","内存":"16G","硬盘":"1T","类型":"游戏本","主打功能":"高刷电竞","屏幕":"16 英寸 165Hz 屏","配置亮点":"8GB 独立显存"}},
{"id":38,"spu":19,"sku":"冰川银 32G+1T","oldImg":"/upload/sku/l1-gray.jpg","price":8299,"stock":18,"image":"/demo/laptop-gaming-alt.svg","attrs":{"颜色":"冰川银","内存":"32G","硬盘":"1T","类型":"游戏本","主打功能":"高刷电竞","屏幕":"16 英寸 165Hz 屏","配置亮点":"8GB 独立显存"}},
{"id":39,"spu":20,"sku":"银灰色 16G+512G","oldImg":"/upload/sku/l1-gray.jpg","price":4999,"stock":40,"image":"/demo/laptop-flip.svg","attrs":{"颜色":"银灰色","内存":"16G","硬盘":"512G","类型":"二合一本","主打功能":"手写触控","屏幕":"13.5 英寸触控屏","配置亮点":"360° 翻转转轴"}},
{"id":40,"spu":20,"sku":"深空灰 16G+1T","oldImg":"/upload/sku/l1-dark.jpg","price":5399,"stock":30,"image":"/demo/laptop-flip-alt.svg","attrs":{"颜色":"深空灰","内存":"16G","硬盘":"1T","类型":"二合一本","主打功能":"手写触控","屏幕":"13.5 英寸触控屏","配置亮点":"360° 翻转转轴"}},
{"id":41,"spu":21,"sku":"银灰色 8G+512G","oldImg":"/upload/sku/l1-gray.jpg","price":2699,"stock":80,"image":"/demo/laptop-basic.svg","attrs":{"颜色":"银灰色","内存":"8G","硬盘":"512G","类型":"办公本","主打功能":"文档办公","屏幕":"15.6 英寸全高清屏","配置亮点":"独立数字键盘"}},
{"id":42,"spu":21,"sku":"雾蓝色 16G+512G","oldImg":"/upload/sku/l1-dark.jpg","price":3099,"stock":58,"image":"/demo/laptop-basic-alt.svg","attrs":{"颜色":"雾蓝色","内存":"16G","硬盘":"512G","类型":"办公本","主打功能":"文档办公","屏幕":"15.6 英寸全高清屏","配置亮点":"独立数字键盘"}},
{"id":43,"spu":22,"sku":"象牙白","oldImg":"/upload/sku/e1-white.jpg","price":259,"stock":100,"image":"/demo/voice.svg","attrs":{"颜色":"象牙白","类型":"入耳式","主打功能":"通话降噪","设计":"每侧双麦克风","配置亮点":"抗风噪拾音"}},
{"id":44,"spu":22,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":259,"stock":95,"image":"/demo/voice-alt.svg","attrs":{"颜色":"曜石黑","类型":"入耳式","主打功能":"通话降噪","设计":"每侧双麦克风","配置亮点":"抗风噪拾音"}},
{"id":45,"spu":23,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":399,"stock":85,"image":"/demo/gaming-headset.svg","attrs":{"颜色":"曜石黑","类型":"头戴式","主打功能":"低延迟游戏","设计":"2.4GHz 无线接收器","配置亮点":"可拆卸麦克风"}},
{"id":46,"spu":23,"sku":"雾紫色","oldImg":"/upload/sku/e1-white.jpg","price":399,"stock":70,"image":"/demo/gaming-headset-alt.svg","attrs":{"颜色":"雾紫色","类型":"头戴式","主打功能":"低延迟游戏","设计":"2.4GHz 无线接收器","配置亮点":"可拆卸麦克风"}},
{"id":47,"spu":24,"sku":"暖白色","oldImg":"/upload/sku/e1-white.jpg","price":329,"stock":90,"image":"/demo/speaker.svg","attrs":{"颜色":"暖白色","类型":"蓝牙音箱","主打功能":"户外外放","设计":"双单元立体声","配置亮点":"连续播放 12 小时"}},
{"id":48,"spu":24,"sku":"曜石黑","oldImg":"/upload/sku/e1-black.jpg","price":329,"stock":85,"image":"/demo/speaker-alt.svg","attrs":{"颜色":"曜石黑","类型":"蓝牙音箱","主打功能":"户外外放","设计":"双单元立体声","配置亮点":"连续播放 12 小时"}}
]';

START TRANSACTION;

-- 只迁移原始样例，并使旧版详情缓存失效。已改价、下架等运营状态不变。
UPDATE product_spu p JOIN JSON_TABLE(@products, '$[*]' COLUMNS(
    id INT PATH '$.id', cat INT PATH '$.cat', old_name VARCHAR(200) PATH '$.old',
    old_sub VARCHAR(255) PATH '$.oldSub', old_img VARCHAR(255) PATH '$.oldImg',
    title VARCHAR(200) PATH '$.name', sub VARCHAR(255) PATH '$.sub',
    body VARCHAR(1000) PATH '$.detail', base VARCHAR(100) PATH '$.base'
)) d ON p.id=d.id AND p.category_id=d.cat
SET p.name=d.title, p.subtitle=d.sub, p.detail=d.body, p.main_image=CONCAT(d.base,'.svg'),
    p.images=JSON_ARRAY(CONCAT(d.base,'.svg'),CONCAT(d.base,'-alt.svg')), p.content_version=p.content_version+1
WHERE p.deleted=0 AND p.name=d.old_name AND p.subtitle=d.old_sub AND p.main_image=d.old_img
    AND p.detail IS NULL AND p.images IS NULL;

INSERT IGNORE INTO product_spu (id,category_id,name,subtitle,main_image,images,detail,price)
SELECT d.id,d.cat,d.title,d.sub,CONCAT(d.base,'.svg'),
    JSON_ARRAY(CONCAT(d.base,'.svg'),CONCAT(d.base,'-alt.svg')),d.body,d.price
FROM JSON_TABLE(@products, '$[*]' COLUMNS(
    id INT PATH '$.id', cat INT PATH '$.cat', title VARCHAR(200) PATH '$.name', sub VARCHAR(255) PATH '$.sub',
    body VARCHAR(1000) PATH '$.detail', base VARCHAR(100) PATH '$.base', price DECIMAL(10,2) PATH '$.price'
)) d;

-- SKU 仅随对应的样例主图升级，不改库存、价格、所属商品或历史订单快照。
UPDATE product_sku s JOIN product_spu p ON p.id=s.spu_id AND p.deleted=0
JOIN JSON_TABLE(@variants, '$[*]' COLUMNS(
    id INT PATH '$.id', spu INT PATH '$.spu', sku VARCHAR(200) PATH '$.sku', old_img VARCHAR(255) PATH '$.oldImg',
    img VARCHAR(255) PATH '$.image', attributes_json JSON PATH '$.attrs'
)) d ON s.id=d.id AND s.spu_id=d.spu AND p.main_image=REPLACE(d.img,'-alt.svg','.svg')
SET s.attrs=d.attributes_json, s.image=d.img
WHERE s.deleted=0 AND s.sku_name=d.sku AND s.image=d.old_img;

INSERT IGNORE INTO product_sku (id,spu_id,sku_name,attrs,price,stock,image)
SELECT d.id,d.spu,d.sku,d.attributes_json,d.price,d.stock,d.img
FROM JSON_TABLE(@variants, '$[*]' COLUMNS(
    id INT PATH '$.id', spu INT PATH '$.spu', sku VARCHAR(200) PATH '$.sku', attributes_json JSON PATH '$.attrs',
    price DECIMAL(10,2) PATH '$.price', stock INT PATH '$.stock', img VARCHAR(255) PATH '$.image'
)) d JOIN product_spu p ON p.id=d.spu AND p.deleted=0 AND p.main_image=REPLACE(d.img,'-alt.svg','.svg');

SET @products=NULL, @variants=NULL;
COMMIT;

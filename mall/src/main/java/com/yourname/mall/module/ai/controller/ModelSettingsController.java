package com.yourname.mall.module.ai.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.ai.service.*;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/ai-settings")
public class ModelSettingsController {
    private final ModelSettings settings;
    private final ModelProbe probe;
    private final AssistantPrompt prompts;
    private final AiUsage usage;

    @GetMapping
    public Result<?> read() { return Result.success(settings.view()); }

    @PutMapping
    public Result<?> save(@Valid @RequestBody ModelSettings.Input input) {
        settings.save(input);
        return read();
    }

    @DeleteMapping
    public Result<?> restore() {
        settings.restore();
        return read();
    }

    @PostMapping({"/test","/models/{id}/test"})
    public Result<Void> test(@PathVariable(required=false) Long id) {
        return probe.test(id) ? Result.success() : Result.fail("未收到有效回复，请检查网络、地址、模型 ID、密钥及接口类型");
    }

    @GetMapping("/models")
    public Result<?> models() { return Result.success(settings.catalog()); }

    @PostMapping("/models")
    public Result<?> add(@Valid @RequestBody ModelSettings.Edit input) {
        settings.edit(null,input);
        return models();
    }

    @PutMapping("/models/{id}")
    public Result<?> update(@PathVariable long id,@Valid @RequestBody ModelSettings.Edit input) {
        settings.edit(id,input);
        return models();
    }

    @DeleteMapping("/models/{id}")
    public Result<?> remove(@PathVariable long id) {
        settings.remove(id);
        return models();
    }

    @PutMapping("/routing")
    public Result<?> select(@Valid @RequestBody ModelSettings.Routing routing) {
        settings.select(routing);
        return models();
    }

    @GetMapping("/prompt")
    public Result<?> prompt() { return Result.success(prompts.history()); }

    @PutMapping("/prompt")
    public Result<?> publish(@Valid @RequestBody AssistantPrompt.Revision input) {
        prompts.publish(input);
        return prompt();
    }

    @GetMapping("/overview")
    public Result<?> overview(@RequestParam(defaultValue="false") boolean tests, @RequestParam(defaultValue="false") boolean knowledge) {
        return Result.success(usage.overview(tests,knowledge));
    }

    @GetMapping("/calls")
    public Result<?> calls(@RequestParam(defaultValue="false") boolean tests, @RequestParam(defaultValue="false") boolean knowledge,
                           @RequestParam(required=false) AiUsage.Outcome outcome,
                           @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(usage.records(tests,knowledge,outcome,pageNo));
    }
}


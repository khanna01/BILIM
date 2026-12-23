package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.service.ItemTranslator;
import com.ssafy.bilim.item.service.TranslationStore;
import com.ssafy.bilim.item.service.TranslationStore.Entry;
import com.ssafy.bilim.item.service.TranslationStore.Text;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/items/{id}/translations")
@RequiredArgsConstructor
public class TranslationController {
    private final TranslationStore store;
    private final ItemTranslator translator;

    public record Edit(@NotNull Long sourceVersion, @NotNull Long revision,
                       @NotBlank @Size(max = 200) String name, @Size(max = 2000) String description,
                       Boolean autoUpdate) {}
    public record Draft(long sourceVersion, Text text) {}

    @GetMapping
    public java.util.List<String> needsReview(@PathVariable long id) {
        return store.needsReview(id);
    }

    @GetMapping("/{locale}")
    public Entry read(@PathVariable long id, @PathVariable String locale) {
        return store.read(id, locale);
    }

    @PutMapping("/{locale}")
    public Entry save(@PathVariable long id, @PathVariable String locale, @Valid @RequestBody Edit edit) {
        return store.save(id, locale, edit.sourceVersion(), edit.revision(),
                new Text(edit.name().strip(), edit.description()), Boolean.TRUE.equals(edit.autoUpdate()));
    }

    @PostMapping("/{locale}/regenerate")
    public Draft draft(@PathVariable long id, @PathVariable String locale) {
        var item = store.source(id, locale);
        var source = new Text(item.getName(), item.getDescription());
        return new Draft(item.getSourceVersion(), translator.translate(source, item.getSourceLocale(), locale));
    }
}

package ru.example.instruments.api;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.example.instruments.model.MusicalInstrument;
import ru.example.instruments.service.MusicalInstrumentService;

import java.net.URI;
import java.util.List;


@RestController
@RequestMapping("/api/instruments")
public class InstrumentRestController {

    private final MusicalInstrumentService service;

    public InstrumentRestController(MusicalInstrumentService service) {
        this.service = service;
    }

    @GetMapping
    public List<MusicalInstrument> all() {
        return service.all();
    }

    @GetMapping("/{id:\\d+}")
    public MusicalInstrument one(@PathVariable long id) {
        return findOrThrow(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MusicalInstrument> create(@Valid @RequestBody MusicalInstrument instrument) {
        instrument.setId(null);
        MusicalInstrument saved = service.add(instrument);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(saved);
    }

    @PutMapping(value = "/{id:\\d+}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public MusicalInstrument update(@PathVariable long id,
                                    @Valid @RequestBody MusicalInstrument instrument) {
        instrument.setId(id);
        if (!service.update(instrument)) {
            throw notFound(id);
        }
        return findOrThrow(id);
    }

    @DeleteMapping("/{id:\\d+}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        if (!service.delete(id)) {
            throw notFound(id);
        }
        return ResponseEntity.noContent().build();
    }

    private MusicalInstrument findOrThrow(long id) {
        return service.find(id).orElseThrow(() -> notFound(id));
    }

    private ResponseStatusException notFound(long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Запись №" + id + " не найдена");
    }
}

// Rescheduling: when a date is chosen, load the free times of the appointment's branch from the server,
// so the list only offers times that are still free.
document.querySelectorAll('.fecha-reprogramar').forEach((fecha) => {
    fecha.addEventListener('change', async () => {
        const horario = document.getElementById('horario-' + fecha.dataset.cita);
        if (!fecha.value) {
            horario.innerHTML = '<option value="">Elige primero la fecha</option>';
            return;
        }
        const consulta = new URLSearchParams({sedeId: fecha.dataset.sede, fecha: fecha.value});
        try {
            const respuesta = await fetch(horario.dataset.url + '?' + consulta);
            horario.innerHTML = respuesta.ok
                ? await respuesta.text()
                : '<option value="">No se pudieron cargar los horarios</option>';
        } catch (error) {
            horario.innerHTML = '<option value="">No se pudieron cargar los horarios</option>';
        }
    });
});

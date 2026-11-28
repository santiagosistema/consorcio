package br.com.santiagopinheiro.controller.web;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import br.com.santiagopinheiro.dto.CotaMeuConsorcioDTO;
import br.com.santiagopinheiro.dto.ParcelaUnificadaDTO;
import br.com.santiagopinheiro.dto.UsuarioMeuConsorcioDTO;
import br.com.santiagopinheiro.model.CotaParticipante;
import br.com.santiagopinheiro.model.Parcela;
import br.com.santiagopinheiro.model.Usuario;
import br.com.santiagopinheiro.repository.CotaParticipanteRepository;
import br.com.santiagopinheiro.repository.ParcelaRepository;
import br.com.santiagopinheiro.repository.UsuarioRepository;

@Controller
@RequestMapping("meuconsorcio")
public class MeuConsorcioController {

	private final UsuarioRepository usuarioRepository;
	private final CotaParticipanteRepository cotaParticipanteRepository;
	private final ParcelaRepository parcelaRepository;

	public MeuConsorcioController(UsuarioRepository usuarioRepository,
			CotaParticipanteRepository cotaParticipanteRepository,
			ParcelaRepository parcelaRepository) {

		this.usuarioRepository = usuarioRepository;
		this.cotaParticipanteRepository = cotaParticipanteRepository;
		this.parcelaRepository = parcelaRepository;
	}

	@GetMapping({"/",""})
	public String meuConsorcio(Model model) {
		
		/* Captura usuário autenticado */
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		
		String cpfLogado = authentication.getName();
		
		/* Checa se é usuário padrão 9999999999 */
		if(cpfLogado.equalsIgnoreCase("99999999999")) {
			model.addAttribute("msg","Usuário padrão <strong>Administrador</strong> não possui acesso a funcionalidade Meu consórcio.");
			return "home";
		}
		
		
		
		Usuario usuario = usuarioRepository.findByCpf(cpfLogado).orElse(null);
		
		String situacaoConsorcio = "ADIMPLENTE";
		
		
		if (usuario != null) {

			UsuarioMeuConsorcioDTO usuarioDTO = new UsuarioMeuConsorcioDTO(
					usuario.getNome(),
					usuario.getEmail(),
					usuario.getTelefone()
					);
					
			
			
			/* cota_participante 
			 * tem percentual, cota_id, usuario, grupo
			 * */
			List<CotaParticipante> cotas = cotaParticipanteRepository.findByCotaByUsuarioId(usuario.getId());
			
			if(cotas.isEmpty() || cotas.size() == 0) {
				model.addAttribute("msg","Usuário não está atualmente em <strong>nenhum grupo ativo de consórcio</strong>.");
				return "home";
			}
			
			int qtdCotas = cotas.size();
			
			if (cotas.isEmpty()) {
				model.addAttribute("msg","Usuário não está atualmente em <strong>nenhum grupo ativo de consórcio</strong>.");
			    return "home";
			}
			
			CotaParticipante cota0 = cotas.get(0);
			int qtdParcelasTotal = cota0.getGrupo().getTotalCotas();
			
			double valorCotaDoGrupo = cota0.getGrupo().getValorCota();
			
			double somaDasCotas = 0;
			
			double somaCartasCredito = 0;
			
			double somaCartasContemplada = 0;
			
			
			List<CotaMeuConsorcioDTO> cotasMeuConsorcioDTO = new ArrayList<>();
			
			Long grupoId = cota0.getGrupo().getId();
			Long usuarioId = cota0.getUsuario().getId();
			
			
			List<Parcela> todasParcelasUsuario = parcelaRepository.findByGrupo_IdAndUsuario_IdOrderByNumeroParcelaAsc(grupoId, usuarioId);
			
			
			Map<YearMonth, ParcelaUnificadaDTO> agrupadas = new HashMap<>();
			
			//FOR QUE VAI UNIFICAR DUAS PARCELAS EM UMA SÓ
			for(Parcela p : todasParcelasUsuario) {
				
				if(p.getSituacao().equalsIgnoreCase("atraso")) {
					situacaoConsorcio = "ATRASO";
				}
				
				YearMonth mes = YearMonth.from(p.getDtVencimento());
				
				ParcelaUnificadaDTO existente = agrupadas.get(mes);
				
				
				
				if(existente == null) {
					agrupadas.put(mes, 
							new ParcelaUnificadaDTO(
									mes,
									p.getSituacao(),
									p.getValorDevido(),
									p.getDtPagamento()
									)
							);
				}else {
					LocalDate dataPagamento = existente.dataPagamento() != null
							? existente.dataPagamento()
							: p.getDtPagamento();
					
					agrupadas.put(mes,
							new ParcelaUnificadaDTO(
									mes,
									existente.situacao(),
									existente.valorSomado() + (p.getValorDevido()),
									dataPagamento
											)
									
								);
				}
			}//for
			
			List<ParcelaUnificadaDTO> parcelasUnificadaDTOs = new ArrayList<>(agrupadas.values());
			
			parcelasUnificadaDTOs.sort(
					Comparator.comparing(ParcelaUnificadaDTO::mesReferencia)
			);
			
			
			
			Set<YearMonth> mesesPagos = new HashSet<>();
			
			for(Parcela p : todasParcelasUsuario) {
				
				if("paga".equalsIgnoreCase(p.getSituacao())) {
					YearMonth mes = YearMonth.from(p.getDtVencimento());
					
					mesesPagos.add(mes);
				}
				
			}
			
			int qtdParcelasPagas = mesesPagos.size();
			
			if(qtdParcelasTotal <= 0) {
				model.addAttribute("msg","Não foram localizadas parcelas para este usuário.");
				return "home";
						}
			double percentualParcPagas = ((double) qtdParcelasPagas / qtdParcelasTotal) * 100; 
			
			
			
			/* FOR QUE PERCORRE AS COTAS e gera uma cotaDTO personalizável*/
			for(CotaParticipante cp : cotas) {
				
				//achar valor total parcela das cotas
				double percentual = cp.getPercentualParticipacao().doubleValue() / 100;
				somaDasCotas += (valorCotaDoGrupo * percentual);
				
				//achar valor total das cartas de credito
				somaCartasCredito += ((qtdParcelasTotal * valorCotaDoGrupo)*percentual);
				
				
				if(cp.getCota().getSituacaoCota().equalsIgnoreCase("contemplada")) {
					somaCartasContemplada += ((qtdParcelasTotal * valorCotaDoGrupo)*percentual);
				}
				
				CotaMeuConsorcioDTO meuConsorcioDTO = new CotaMeuConsorcioDTO(
						cp.getCota().getNumeroCota(),
						cp.getCota().getSituacaoCota(),
						cp.getPercentualParticipacao().doubleValue(),
						valorCotaDoGrupo * percentual
						);
				
				cotasMeuConsorcioDTO.add(meuConsorcioDTO);
				
			}//for
			
			/* Atributos necessários na página */
			model.addAttribute("valorCotaDoGrupo", valorCotaDoGrupo);
			model.addAttribute("somaDasCotas", somaDasCotas);
			model.addAttribute("somaCartasCredito", somaCartasCredito);
			model.addAttribute("somaCartasContempladas", somaCartasContemplada);
			model.addAttribute("cotasMeuConsorcio",cotasMeuConsorcioDTO);
			model.addAttribute("qtdParcelasPagas", qtdParcelasPagas);
			model.addAttribute("qtdParcelas", qtdParcelasTotal);
			model.addAttribute("percentParcPagas", percentualParcPagas);
			model.addAttribute("parcelasExtrato", parcelasUnificadaDTOs);
			model.addAttribute("situacaoConsorcio", situacaoConsorcio);
			model.addAttribute("usuario", usuario);
			model.addAttribute("qtdCotas",qtdCotas);
			
			
			return "meuconsorcio";
		}//if
		
		model.addAttribute("msg","Não possível acessar a página. Usuário não localizado no banco de dados.");
		return "home";
		
	}

}

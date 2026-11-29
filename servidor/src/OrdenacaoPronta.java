// Servidor -> Cliente: ordenacao concluida; informa o tempo gasto
// (usado pelo cliente para calibrar o tamanho dos pedacos de cada maquina).
public class OrdenacaoPronta extends Comunicado
{
	private long tempoNs;

	public OrdenacaoPronta (long tempoNs)
	{
		this.tempoNs = tempoNs;
	}

	public long getTempoNs ()
	{
		return this.tempoNs;
	}

	public String toString ()
	{
		return "ordenacao pronta em "+(this.tempoNs/1_000_000.0)+" ms";
	}
}

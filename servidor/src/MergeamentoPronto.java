// Servidor -> Cliente: mergeamento concluido; informa o tempo gasto.
public class MergeamentoPronto extends Comunicado
{
	private long tempoNs;

	public MergeamentoPronto (long tempoNs)
	{
		this.tempoNs = tempoNs;
	}

	public long getTempoNs ()
	{
		return this.tempoNs;
	}

	public String toString ()
	{
		return "mergeamento pronto em "+(this.tempoNs/1_000_000.0)+" ms";
	}
}
